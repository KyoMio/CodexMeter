package com.kmnexus.codexmeter.data.repository

import com.kmnexus.codexmeter.core.concurrency.VersionedStateGuard
import com.kmnexus.codexmeter.data.local.dao.ProviderAccountDao
import com.kmnexus.codexmeter.data.preferences.CurrentAccountSelection
import com.kmnexus.codexmeter.data.preferences.CurrentAccountStore
import com.kmnexus.codexmeter.domain.account.AccountRenameUseCase
import com.kmnexus.codexmeter.domain.account.AccountSwitchRefreshRequester
import com.kmnexus.codexmeter.domain.account.CurrentAccountStateRepublisher
import com.kmnexus.codexmeter.domain.account.DefaultAccountSelectUseCase
import com.kmnexus.codexmeter.domain.account.NoopAccountSwitchRefreshRequester
import com.kmnexus.codexmeter.domain.account.NoopCurrentAccountStateRepublisher
import com.kmnexus.codexmeter.domain.model.LocalAccountId
import com.kmnexus.codexmeter.domain.model.ProviderAccount
import com.kmnexus.codexmeter.domain.model.ProviderId
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class AccountMutationRepository(
    private val providerAccountDao: ProviderAccountDao,
    private val currentAccountStore: CurrentAccountStore,
    private val accountSelectRefreshRequester: AccountSwitchRefreshRequester = NoopAccountSwitchRefreshRequester,
    private val currentAccountStateRepublisher: CurrentAccountStateRepublisher = NoopCurrentAccountStateRepublisher,
    private val clock: Clock,
    private val refreshScope: CoroutineScope? = null,
    private val stateGuard: VersionedStateGuard,
    private val notificationTargetBoundary: com.kmnexus.codexmeter.notification.NotificationTargetBoundary =
        com.kmnexus.codexmeter.notification.NotificationTargetBoundary(),
) : DefaultAccountSelectUseCase, AccountRenameUseCase {
    override suspend fun persistDefaultAccountSelection(
        providerId: ProviderId,
        localAccountId: LocalAccountId,
    ): Boolean {
        stateGuard.beginEdit()
        try {
            val account = providerAccountDao.getById(localAccountId.value)
                ?.takeIf { it.providerId == providerId.value }
                ?.toDomain()
                ?: return false

            notificationTargetBoundary.serialize {
                currentAccountStore.updateCurrentAccountSelection(
                    CurrentAccountSelection(
                        providerId = account.providerId,
                        localAccountId = account.localAccountId,
                    ),
                )
            }
            return true
        } finally {
            stateGuard.endEdit()
        }
    }

    override suspend fun refreshSelectedAccount(
        providerId: ProviderId,
        localAccountId: LocalAccountId,
    ) {
        val account = providerAccountDao.getById(localAccountId.value)
            ?.takeIf { it.providerId == providerId.value }
            ?.toDomain()
            ?: return
        val scope = refreshScope
        if (scope != null) {
            scope.launch {
                runPostMutationEffect {
                    accountSelectRefreshRequester.requestAccountSwitchRefresh(account)
                }
            }.join()
        } else {
            runPostMutationEffect {
                accountSelectRefreshRequester.requestAccountSwitchRefresh(account)
            }
        }
    }

    override suspend fun renameAccount(
        providerId: ProviderId,
        localAccountId: LocalAccountId,
        displayName: String,
    ): ProviderAccount? {
        stateGuard.beginEdit()
        val renamedAccount = try {
            val existing = providerAccountDao.getById(localAccountId.value)
                ?.takeIf { it.providerId == providerId.value }
                ?: return null
            val renamed = existing.toDomain().renamedTo(displayName = displayName, updatedAt = clock.instant())
            val updatedRows = providerAccountDao.updateDisplayName(
                providerId = renamed.providerId.value,
                localAccountId = renamed.localAccountId.value,
                displayName = renamed.displayName,
                avatarInitial = renamed.avatarInitial,
                updatedAt = renamed.updatedAt.toEpochMilli(),
            )
            if (updatedRows == 0) return null

            providerAccountDao.getById(localAccountId.value)?.toDomain()
                ?: return null
        } finally {
            stateGuard.endEdit()
        }
        val currentSelection = currentAccountStore.currentAccountSelection()
        if (currentSelection?.providerId == providerId && currentSelection.localAccountId == localAccountId) {
            runPostMutationEffect {
                currentAccountStateRepublisher.republishCurrentAccountState(renamedAccount)
            }
        }

        return renamedAccount
    }

    private suspend fun runPostMutationEffect(effect: suspend () -> Unit) {
        try {
            effect()
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
        }
    }
}
