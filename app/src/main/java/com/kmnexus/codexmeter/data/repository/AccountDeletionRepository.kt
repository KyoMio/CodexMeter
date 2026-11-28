package com.kmnexus.codexmeter.data.repository

import androidx.room.withTransaction
import com.kmnexus.codexmeter.core.concurrency.VersionedStateGuard
import com.kmnexus.codexmeter.data.local.db.CodexMeterDatabase
import com.kmnexus.codexmeter.data.preferences.CurrentAccountSelection
import com.kmnexus.codexmeter.data.preferences.CurrentAccountStore
import com.kmnexus.codexmeter.data.secure.ProviderSessionEnvelope
import com.kmnexus.codexmeter.data.secure.SecureSessionStore
import com.kmnexus.codexmeter.domain.account.DeletedAccountStateCleanup
import com.kmnexus.codexmeter.domain.account.DeletedAccountStateCleaner
import com.kmnexus.codexmeter.domain.model.LocalAccountId
import com.kmnexus.codexmeter.domain.model.ProviderId
import com.kmnexus.codexmeter.domain.settings.NotificationAccountSelection
import com.kmnexus.codexmeter.domain.settings.NotificationPreferenceStore
import com.kmnexus.codexmeter.notification.NotificationTargetBoundary

class AccountDeletionRepository(
    private val database: CodexMeterDatabase,
    private val secureSessionStore: SecureSessionStore,
    private val currentAccountStore: CurrentAccountStore,
    private val deletedAccountStateCleaner: DeletedAccountStateCleaner,
    private val localDataDeleter: AccountLocalDataDeleter = RoomAccountLocalDataDeleter(database),
    private val notificationPreferenceStore: NotificationPreferenceStore? = null,
    private val stateGuard: VersionedStateGuard,
    internal val notificationTargetBoundary: NotificationTargetBoundary = NotificationTargetBoundary(),
) {
    suspend fun deleteAccount(
        providerId: ProviderId,
        localAccountId: LocalAccountId,
    ) {
        stateGuard.beginEdit()
        try {
            deleteAccountGuarded(providerId = providerId, localAccountId = localAccountId)
        } finally {
            stateGuard.endEdit()
        }
    }

    private suspend fun deleteAccountGuarded(
        providerId: ProviderId,
        localAccountId: LocalAccountId,
    ) {
        val providerValue = providerId.value
        val localValue = localAccountId.value

        var selectionFallbackWritten = false
        var previousSelection: CurrentAccountSelection? = null
        var nextSelection: CurrentAccountSelection? = null
        var sessionBeforeDelete: ProviderSessionEnvelope? = null

        val deletedAccountStateCleanup = runCatching {
            deletedAccountStateCleaner.clearDeletedAccountState(
                providerId = providerId,
                localAccountId = localAccountId,
            )
        }.getOrElse { throw it }

        try {
            notificationTargetBoundary.serialize {
                previousSelection = currentAccountStore.currentAccountSelection()
                nextSelection = nextCurrentSelectionAfterDeleting(
                    providerId = providerId,
                    deletedLocalAccountId = localAccountId,
                    currentSelection = previousSelection,
                )
                if (previousSelection?.providerId == providerId &&
                    previousSelection?.localAccountId == localAccountId
                ) {
                    currentAccountStore.updateCurrentAccountSelection(nextSelection)
                    selectionFallbackWritten = true
                }
                sessionBeforeDelete = secureSessionStore.load(
                    providerId = providerValue,
                    localAccountId = localValue,
                )
                secureSessionStore.delete(
                    providerId = providerValue,
                    localAccountId = localValue,
                )
                localDataDeleter.deleteLocalData(providerId = providerId, localAccountId = localAccountId)
            }
        } catch (throwable: Throwable) {
            val selectionRollback = if (selectionFallbackWritten) {
                SelectionRollback(previousSelection = previousSelection, nextSelection = nextSelection)
            } else {
                null
            }
            compensateDeleteFailure(
                DeleteCompensationContext(
                    providerId = providerValue,
                    localAccountId = localValue,
                    deletedAccountStateCleanup = deletedAccountStateCleanup,
                    sessionBeforeDelete = sessionBeforeDelete,
                    selectionRollback = selectionRollback,
                ),
            )
            throw throwable
        }

        rebindNotificationAccountAfterDelete(
            providerId = providerId,
            localAccountId = localAccountId,
        )
    }

    private suspend fun compensateDeleteFailure(context: DeleteCompensationContext) {
        context.deletedAccountStateCleanup?.let { cleanup ->
            runCatching { cleanup.restore() }
        }
        context.sessionBeforeDelete?.let { envelopeBeforeDelete ->
            runCatching {
                notificationTargetBoundary.serialize {
                    val current = secureSessionStore.load(
                        providerId = context.providerId,
                        localAccountId = context.localAccountId,
                    )
                    if (current == null) {
                        secureSessionStore.save(envelopeBeforeDelete)
                    }
                }
            }
        }
        context.selectionRollback?.let { rollback ->
            runCatching {
                notificationTargetBoundary.serialize {
                    val current = currentAccountStore.currentAccountSelection()
                    if (current == rollback.nextSelection) {
                        currentAccountStore.updateCurrentAccountSelection(rollback.previousSelection)
                    }
                }
            }
        }
    }

    private class SelectionRollback(
        val previousSelection: CurrentAccountSelection?,
        val nextSelection: CurrentAccountSelection?,
    )

    private class DeleteCompensationContext(
        val providerId: String,
        val localAccountId: String,
        val deletedAccountStateCleanup: DeletedAccountStateCleanup?,
        val sessionBeforeDelete: ProviderSessionEnvelope?,
        val selectionRollback: SelectionRollback?,
    )

    private suspend fun rebindNotificationAccountAfterDelete(
        providerId: ProviderId,
        localAccountId: LocalAccountId,
    ) {
        val store = notificationPreferenceStore ?: return
        runCatching {
            notificationTargetBoundary.serialize {
                val preferences = store.notificationPreferences()
                val bound = preferences.persistentNotificationAccount
                if (bound?.providerId != providerId || bound.localAccountId != localAccountId) {
                    return@serialize
                }
                val fallback = currentAccountStore.currentAccountSelection()
                store.updateNotificationPreferences(
                    preferences.copy(
                        persistentNotificationAccount = fallback?.let {
                            NotificationAccountSelection(
                                providerId = it.providerId,
                                localAccountId = it.localAccountId,
                            )
                        },
                    ),
                )
            }
        }
    }

    private suspend fun nextCurrentSelectionAfterDeleting(
        providerId: ProviderId,
        deletedLocalAccountId: LocalAccountId,
        currentSelection: CurrentAccountSelection?,
    ): CurrentAccountSelection? {
        if (currentSelection?.providerId != providerId ||
            currentSelection.localAccountId != deletedLocalAccountId
        ) {
            return currentSelection
        }

        val providerAccountDao = database.providerAccountDao()
        providerAccountDao
            .listByProvider(providerId.value)
            .filterNot { it.localAccountId == deletedLocalAccountId.value }
            .firstOrNull()
            ?.let { account ->
                return CurrentAccountSelection(
                    providerId = providerId,
                    localAccountId = LocalAccountId(account.localAccountId),
                )
            }
        return providerAccountDao.listAll()
            .filterNot { it.localAccountId == deletedLocalAccountId.value }
            .filterNot { it.status == "deleted" }
            .firstOrNull()
            ?.let { account ->
                CurrentAccountSelection(
                    providerId = ProviderId(account.providerId),
                    localAccountId = LocalAccountId(account.localAccountId),
                )
            }
    }
}

interface AccountLocalDataDeleter {
    suspend fun deleteLocalData(
        providerId: ProviderId,
        localAccountId: LocalAccountId,
    )
}

class RoomAccountLocalDataDeleter(
    private val database: CodexMeterDatabase,
) : AccountLocalDataDeleter {
    override suspend fun deleteLocalData(
        providerId: ProviderId,
        localAccountId: LocalAccountId,
    ) {
        val providerValue = providerId.value
        val localValue = localAccountId.value
        database.withTransaction {
            val account = database.providerAccountDao().getById(localValue)
                ?.takeIf { it.providerId == providerValue }

            database.quotaSnapshotDao().deleteForAccount(
                providerId = providerValue,
                localAccountId = localValue,
            )
            database.refreshAttemptDao().deleteForAccount(
                providerId = providerValue,
                localAccountId = localValue,
            )
            database.alertStateDao().deleteForAccount(
                providerId = providerValue,
                localAccountId = localValue,
            )
            if (account != null) {
                database.providerAccountDao().delete(account)
            }
        }
    }
}
