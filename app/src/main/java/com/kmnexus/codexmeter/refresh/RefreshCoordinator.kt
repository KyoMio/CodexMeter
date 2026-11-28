package com.kmnexus.codexmeter.refresh

import com.kmnexus.codexmeter.core.concurrency.SnapshotEpoch
import com.kmnexus.codexmeter.core.concurrency.VersionedStateGuard
import com.kmnexus.codexmeter.domain.model.AccountStatus
import com.kmnexus.codexmeter.domain.model.LocalAccountId
import com.kmnexus.codexmeter.domain.model.ProviderAccount
import com.kmnexus.codexmeter.domain.model.ProviderId
import com.kmnexus.codexmeter.domain.model.RefreshAttemptId
import com.kmnexus.codexmeter.domain.quota.CurrentQuotaState
import com.kmnexus.codexmeter.domain.quota.CurrentQuotaStateFactory
import com.kmnexus.codexmeter.domain.quota.QuotaSnapshot
import com.kmnexus.codexmeter.domain.refresh.QuotaError
import com.kmnexus.codexmeter.domain.refresh.RefreshAttempt
import com.kmnexus.codexmeter.domain.refresh.RefreshAttemptStatus
import com.kmnexus.codexmeter.domain.refresh.RefreshTrigger
import com.kmnexus.codexmeter.domain.settings.DefaultPrimaryQuotaWindowPreferenceReader
import com.kmnexus.codexmeter.domain.settings.PrimaryQuotaWindowPreferenceReader
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class RefreshCoordinator(
    private val provider: RefreshProvider,
    private val snapshotStore: SnapshotStore,
    private val attemptStore: RefreshAttemptStore,
    private val accountStatusStore: RefreshAccountStatusStore = NoopRefreshAccountStatusStore,
    private val currentQuotaStateFactory: CurrentQuotaStateFactory = CurrentQuotaStateFactory(),
    private val currentQuotaStatePublisher: CurrentQuotaStatePublisher = NoopCurrentQuotaStatePublisher,
    private val primaryQuotaWindowPreferenceReader: PrimaryQuotaWindowPreferenceReader =
        DefaultPrimaryQuotaWindowPreferenceReader,
    private val attemptIdProvider: AttemptIdProvider,
    private val clock: Clock,
    private val stateGuard: VersionedStateGuard,
    private val selectedAccountReader: SelectedAccountReader? = null,
    private val perAccountEffectsPublisher: PerAccountQuotaEffectPublisher = NoopPerAccountQuotaEffectPublisher,
) {
    private val inFlightMutex = Mutex()
    private val inFlight = mutableMapOf<RefreshKey, CompletableDeferred<RefreshResult>>()
    internal var beforeFlightRemoval: suspend () -> Unit = {}

    suspend fun refresh(
        account: ProviderAccount,
        trigger: RefreshTrigger,
    ): RefreshResult {
        val key = RefreshKey(account.providerId, account.localAccountId)
        val flight = inFlightMutex.withLock {
            val existing = inFlight[key]
            if (existing != null) {
                RefreshFlight(deferred = existing, owner = false)
            } else {
                val deferred = CompletableDeferred<RefreshResult>()
                inFlight[key] = deferred
                RefreshFlight(deferred = deferred, owner = true)
            }
        }

        if (!flight.owner) {
            return flight.deferred.await()
        }

        val epoch = stateGuard.captureReadToken(account.localAccountId)
        try {
            val result = executeRefresh(account = account, trigger = trigger, epoch = epoch)
            completeFlight(key = key, deferred = flight.deferred, result = result)
            return result
        } catch (throwable: Throwable) {
            completeFlightExceptionally(key = key, deferred = flight.deferred, throwable = throwable)
            throw throwable
        }
    }

    private suspend fun completeFlight(
        key: RefreshKey,
        deferred: CompletableDeferred<RefreshResult>,
        result: RefreshResult,
    ) {
        withContext(NonCancellable) {
            removeFlight(key = key, deferred = deferred)
            deferred.complete(result)
        }
    }

    private suspend fun completeFlightExceptionally(
        key: RefreshKey,
        deferred: CompletableDeferred<RefreshResult>,
        throwable: Throwable,
    ) {
        withContext(NonCancellable) {
            removeFlight(key = key, deferred = deferred)
            deferred.completeExceptionally(throwable)
        }
    }

    private suspend fun removeFlight(
        key: RefreshKey,
        deferred: CompletableDeferred<RefreshResult>,
    ) {
        beforeFlightRemoval()
        inFlightMutex.withLock {
            if (inFlight[key] === deferred) {
                inFlight.remove(key)
            }
        }
    }

    private suspend fun executeRefresh(
        account: ProviderAccount,
        trigger: RefreshTrigger,
        epoch: SnapshotEpoch,
    ): RefreshResult {
        val startedAt = clock.instant()
        return when (val providerResult = provider.refresh(account = account, trigger = trigger)) {
            is ProviderRefreshResult.Success -> recordSuccess(
                account = account,
                trigger = trigger,
                startedAt = startedAt,
                snapshot = providerResult.snapshot,
                epoch = epoch,
            )

            is ProviderRefreshResult.Failure -> recordFailure(
                account = account,
                trigger = trigger,
                startedAt = startedAt,
                error = providerResult.error,
                epoch = epoch,
            )
        }
    }

    private suspend fun recordSuccess(
        account: ProviderAccount,
        trigger: RefreshTrigger,
        startedAt: Instant,
        snapshot: QuotaSnapshot,
        epoch: SnapshotEpoch,
    ): RefreshResult.Success {
        if (!accountStatusStore.existsAndNotDeleted(account)) {
            return RefreshResult.Success(snapshot = snapshot)
        }
        snapshotStore.save(snapshot)
        val finishedAt = clock.instant()
        val attempt = RefreshAttempt(
            attemptId = attemptIdProvider.nextId(),
            providerId = account.providerId,
            localAccountId = account.localAccountId,
            trigger = trigger,
            startedAt = startedAt,
            finishedAt = finishedAt,
            status = RefreshAttemptStatus.Success,
            errorCode = null,
            httpStatus = null,
            retryable = null,
            userActionRequired = null,
            diagnosticsDigest = null,
        )
        attemptStore.save(attempt)
        val recoveredAccount = if (account.status == AccountStatus.NeedsReauth) {
            accountStatusStore.markActive(account = account, updatedAt = finishedAt)
            account.copy(status = AccountStatus.Active, updatedAt = finishedAt)
        } else {
            account
        }
        publishCurrentState(
            account = recoveredAccount,
            latestSnapshot = snapshot,
            latestAttempt = attempt,
            epoch = epoch,
        )
        return RefreshResult.Success(snapshot = snapshot)
    }

    private suspend fun recordFailure(
        account: ProviderAccount,
        trigger: RefreshTrigger,
        startedAt: Instant,
        error: QuotaError,
        epoch: SnapshotEpoch,
    ): RefreshResult.Failure {
        val lastKnownGood = snapshotStore.latestFor(account)
        if (!accountStatusStore.existsAndNotDeleted(account)) {
            return RefreshResult.Failure(error = error, lastKnownGood = lastKnownGood)
        }
        val previousAttempt = attemptStore.latestFor(account)
        val finishedAt = clock.instant()
        val attempt = RefreshAttempt(
            attemptId = attemptIdProvider.nextId(),
            providerId = account.providerId,
            localAccountId = account.localAccountId,
            trigger = trigger,
            startedAt = startedAt,
            finishedAt = finishedAt,
            status = RefreshAttemptStatus.Failed,
            errorCode = error.safeMessageKey,
            httpStatus = error.httpStatus,
            retryable = error.retryable,
            userActionRequired = error.userActionRequired,
            diagnosticsDigest = error.diagnosticsDigest,
        )
        attemptStore.save(attempt)
        if (error.userActionRequired && needsReauthAfterAuthFailure(previousAttempt, error)) {
            accountStatusStore.markNeedsReauth(account = account, updatedAt = finishedAt)
        }
        publishCurrentState(
            account = account,
            latestSnapshot = lastKnownGood,
            latestAttempt = attempt,
            epoch = epoch,
        )
        return RefreshResult.Failure(error = error, lastKnownGood = lastKnownGood)
    }

    private suspend fun publishCurrentState(
        account: ProviderAccount,
        latestSnapshot: QuotaSnapshot?,
        latestAttempt: RefreshAttempt,
        epoch: SnapshotEpoch,
    ) {
        if (!accountStatusStore.existsAndNotDeleted(account)) return

        val state = currentQuotaStateFactory.create(
            account = account,
            latestSnapshot = latestSnapshot,
            latestAttempt = latestAttempt,
            now = clock.instant(),
            primaryWindowId = primaryQuotaWindowPreferenceReader.primaryQuotaWindowId(),
        )

        try {
            perAccountEffectsPublisher.publishAccountEffects(state)
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
        }

        stateGuard.commitIfFresh(
            epoch = epoch,
            selectedAccountIdProvider = {
                if (selectedAccountReader != null) {
                    selectedAccountReader.selectedAccountId()
                } else {
                    epoch.accountId
                }
            },
        ) {
            currentQuotaStatePublisher.publish(state)
        }
    }

    private data class RefreshKey(
        val providerId: ProviderId,
        val localAccountId: LocalAccountId,
    )

    private data class RefreshFlight(
        val deferred: CompletableDeferred<RefreshResult>,
        val owner: Boolean,
    )
}

fun interface SelectedAccountReader {
    suspend fun selectedAccountId(): LocalAccountId?
}

fun interface PerAccountQuotaEffectPublisher {
    suspend fun publishAccountEffects(state: CurrentQuotaState)
}

private object NoopPerAccountQuotaEffectPublisher : PerAccountQuotaEffectPublisher {
    override suspend fun publishAccountEffects(state: CurrentQuotaState) = Unit
}

fun interface RefreshProvider {
    suspend fun refresh(
        account: ProviderAccount,
        trigger: RefreshTrigger,
    ): ProviderRefreshResult
}

sealed interface ProviderRefreshResult {
    data class Success(val snapshot: QuotaSnapshot) : ProviderRefreshResult
    data class Failure(val error: QuotaError) : ProviderRefreshResult
}

interface SnapshotStore {
    suspend fun save(snapshot: QuotaSnapshot)

    suspend fun latestFor(account: ProviderAccount): QuotaSnapshot?
}

interface RefreshAttemptStore {
    suspend fun save(attempt: RefreshAttempt)

    suspend fun latestFor(account: ProviderAccount): RefreshAttempt? = null
}

interface RefreshAccountStatusStore {
    suspend fun existsAndNotDeleted(account: ProviderAccount): Boolean = true

    suspend fun markNeedsReauth(account: ProviderAccount, updatedAt: Instant)

    suspend fun markActive(account: ProviderAccount, updatedAt: Instant) = Unit
}

private object NoopRefreshAccountStatusStore : RefreshAccountStatusStore {
    override suspend fun markNeedsReauth(account: ProviderAccount, updatedAt: Instant) = Unit
}

interface CurrentQuotaStatePublisher {
    suspend fun publish(state: CurrentQuotaState)
}

private object NoopCurrentQuotaStatePublisher : CurrentQuotaStatePublisher {
    override suspend fun publish(state: CurrentQuotaState) = Unit
}

fun interface AttemptIdProvider {
    fun nextId(): RefreshAttemptId
}

sealed interface RefreshResult {
    data class Success(val snapshot: QuotaSnapshot) : RefreshResult
    data class Failure(
        val error: QuotaError,
        val lastKnownGood: QuotaSnapshot?,
    ) : RefreshResult
}
