package com.kmnexus.codexmeter.domain.auth

import androidx.room.withTransaction
import com.kmnexus.codexmeter.core.concurrency.VersionedStateGuard
import com.kmnexus.codexmeter.data.local.dao.ProviderAccountDao
import com.kmnexus.codexmeter.data.local.dao.QuotaSnapshotDao
import com.kmnexus.codexmeter.data.local.db.CodexMeterDatabase
import com.kmnexus.codexmeter.data.preferences.CurrentAccountSelection
import com.kmnexus.codexmeter.data.preferences.CurrentAccountStore
import com.kmnexus.codexmeter.data.secure.ProviderSessionEnvelope
import com.kmnexus.codexmeter.data.secure.SecureSessionStore
import com.kmnexus.codexmeter.data.repository.toDomain
import com.kmnexus.codexmeter.data.repository.toEntity
import com.kmnexus.codexmeter.domain.model.AccountStatus
import com.kmnexus.codexmeter.domain.model.LocalAccountId
import com.kmnexus.codexmeter.domain.model.ProviderAccount
import com.kmnexus.codexmeter.domain.model.ProviderId
import com.kmnexus.codexmeter.providers.SessionImportRouter
import com.kmnexus.codexmeter.providers.ValidatedSessionImport
import java.time.Clock
import java.util.UUID

class SessionLoginUseCase(
    private val importRouter: SessionImportRouter,
    private val database: CodexMeterDatabase,
    private val accountDao: ProviderAccountDao,
    private val snapshotDao: QuotaSnapshotDao,
    private val currentAccountStore: CurrentAccountStore,
    private val stateGuard: VersionedStateGuard,
    private val clock: Clock = Clock.systemUTC(),
    private val notificationTargetBoundary: com.kmnexus.codexmeter.notification.NotificationTargetBoundary =
        com.kmnexus.codexmeter.notification.NotificationTargetBoundary(),
    private val secureSessionStore: SecureSessionStore? = null,
) {
    suspend fun importApiKey(
        providerId: ProviderId,
        providerDisplayName: String,
        apiKey: String,
        label: String? = null,
        apiBaseUrl: String? = null,
    ): Result<ProviderAccount> = importAndPersist(providerId, providerDisplayName, label) { account ->
        importRouter.importApiKey(apiKey, account, apiBaseUrl)
    }

    suspend fun importCookie(
        providerId: ProviderId,
        providerDisplayName: String,
        cookieValue: String,
        label: String? = null,
    ): Result<ProviderAccount> = importAndPersist(providerId, providerDisplayName, label) { account ->
        importRouter.importCookie(cookieValue, account)
    }

    suspend fun importOAuthPkce(
        providerId: ProviderId,
        providerDisplayName: String,
        code: String,
        verifier: String,
        redirectUri: String,
        label: String? = null,
    ): Result<ProviderAccount> = importAndPersist(providerId, providerDisplayName, label) { account ->
        importRouter.importOAuthPkce(code, verifier, redirectUri, account)
    }

    suspend fun reloginApiKey(
        localAccountId: LocalAccountId,
        apiKey: String,
        apiBaseUrl: String? = null,
    ): Result<ProviderAccount> = reloginAndPersist(localAccountId) { account ->
        importRouter.importApiKey(apiKey, account, apiBaseUrl)
    }

    suspend fun reloginCookie(
        localAccountId: LocalAccountId,
        cookieValue: String,
    ): Result<ProviderAccount> = reloginAndPersist(localAccountId) { account ->
        importRouter.importCookie(cookieValue, account)
    }

    suspend fun reloginOAuthPkce(
        localAccountId: LocalAccountId,
        code: String,
        verifier: String,
        redirectUri: String,
    ): Result<ProviderAccount> = reloginAndPersist(localAccountId) { account ->
        importRouter.importOAuthPkce(code, verifier, redirectUri, account)
    }

    private suspend fun reloginAndPersist(
        localAccountId: LocalAccountId,
        importFn: suspend (ProviderAccount) -> Result<ValidatedSessionImport>,
    ): Result<ProviderAccount> {
        val existing = accountDao.getById(localAccountId.value)?.toDomain()
            ?: return Result.failure(IllegalStateException("Account not found for re-login: ${localAccountId.value}"))
        val account = existing.copy(status = AccountStatus.Active, updatedAt = clock.instant())
        val importResult = importFn(account)
        val result: Result<ProviderAccount>
        if (importResult.isFailure) {
            result = Result.failure(importResult.exceptionOrNull() ?: RuntimeException("Unknown import error"))
        } else {
            val validated = importResult.getOrThrow()
            stateGuard.beginEdit()
            try {
                result = notificationTargetBoundary.serialize {
                    val stillAlive = accountDao.getById(localAccountId.value)
                        ?.takeIf { !it.status.equals(AccountStatus.Deleted.name, ignoreCase = true) }
                    if (stillAlive == null) {
                        Result.failure(
                            IllegalStateException(
                                "Re-login discarded: account ${localAccountId.value} " +
                                    "was deleted while the credential was being validated",
                            ),
                        )
                    } else {
                        commitWithCompensation(
                            envelope = validated.sessionEnvelope,
                            writeRows = {
                                database.withTransaction {
                                    accountDao.upsert(account.toEntity())
                                    snapshotDao.insert(validated.snapshot.toEntity())
                                }
                            },
                            writeSelection = null,
                        )
                        Result.success(account)
                    }
                }
            } finally {
                stateGuard.endEdit()
            }
        }
        return result
    }

    private suspend fun importAndPersist(
        providerId: ProviderId,
        providerDisplayName: String,
        label: String?,
        importFn: suspend (ProviderAccount) -> Result<ValidatedSessionImport>,
    ): Result<ProviderAccount> {
        val now = clock.instant()
        val localAccountId = LocalAccountId("${providerId.value}-${UUID.randomUUID()}")
        val account = ProviderAccount.createNew(
            localAccountId = localAccountId,
            providerId = providerId,
            providerAccountId = null,
            displayName = resolveDisplayName(providerId, providerDisplayName, label),
            now = now,
        )

        val importResult = importFn(account)
        if (importResult.isFailure) {
            return Result.failure(
                importResult.exceptionOrNull() ?: RuntimeException("Unknown import error"),
            )
        }
        val validated = importResult.getOrThrow()
        val snapshot = validated.snapshot
        val envelope = validated.sessionEnvelope

        stateGuard.beginEdit()
        try {
            return notificationTargetBoundary.serialize {
                val selectionNeedsWrite = currentAccountStore.currentAccountSelection() == null
                commitWithCompensation(
                    envelope = envelope,
                    writeRows = {
                        database.withTransaction {
                            accountDao.upsert(account.toEntity())
                            snapshotDao.insert(snapshot.toEntity())
                        }
                    },
                    writeSelection = if (selectionNeedsWrite) {
                        CurrentAccountSelection(
                            providerId = providerId,
                            localAccountId = localAccountId,
                        )
                    } else {
                        null
                    },
                )
                Result.success(account)
            }
        } finally {
            stateGuard.endEdit()
        }
    }

    private suspend fun commitWithCompensation(
        envelope: ProviderSessionEnvelope,
        writeRows: suspend () -> Unit,
        writeSelection: CurrentAccountSelection?,
    ) {
        val store = secureSessionStore
        var previousEnvelope: ProviderSessionEnvelope? = null
        var envelopeWritten = false
        var selectionWritten = false
        val previousSelection = currentAccountStore.currentAccountSelection()

        val commitResult = runCatching {
            if (store != null) {
                previousEnvelope = store.load(
                    providerId = envelope.providerId,
                    localAccountId = envelope.localAccountId,
                )
                store.save(envelope)
                envelopeWritten = true
            }
            if (writeSelection != null) {
                currentAccountStore.updateCurrentAccountSelection(writeSelection)
                selectionWritten = true
            }
            writeRows()
        }
        commitResult.exceptionOrNull()?.let { throwable ->
            if (selectionWritten) {
                runCatching { currentAccountStore.updateCurrentAccountSelection(previousSelection) }
            }
            if (envelopeWritten && store != null) {
                runCatching {
                    if (previousEnvelope == null) {
                        store.delete(
                            providerId = envelope.providerId,
                            localAccountId = envelope.localAccountId,
                        )
                    } else {
                        store.save(previousEnvelope)
                    }
                }
            }
            throw throwable
        }
    }

    private suspend fun resolveDisplayName(
        providerId: ProviderId,
        providerDisplayName: String,
        label: String?,
    ): String {
        val trimmedLabel = label?.trim()
        if (!trimmedLabel.isNullOrEmpty()) {
            return trimmedLabel
        }
        val base = providerDisplayName.trim().ifEmpty { providerId.value }
        val existingCount = accountDao.listByProvider(providerId.value).size
        return if (existingCount == 0) base else "$base #${existingCount + 1}"
    }
}
