package com.kmnexus.codexmeter.app

import com.kmnexus.codexmeter.data.local.dao.ProviderAccountDao
import com.kmnexus.codexmeter.data.preferences.CurrentAccountReader
import com.kmnexus.codexmeter.data.repository.toDomain
import com.kmnexus.codexmeter.domain.model.AccountStatus
import com.kmnexus.codexmeter.domain.model.ProviderAccount

internal class CurrentQuotaRefreshAccountStore(
    private val currentAccountReader: CurrentAccountReader,
    private val providerAccountDao: ProviderAccountDao,
) {
    suspend fun currentAccount(): ProviderAccount? {
        val selection = currentAccountReader.currentAccountSelection() ?: return null
        val account = providerAccountDao.getById(selection.localAccountId.value)?.toDomain() ?: return null
        return account.takeIf {
            it.providerId == selection.providerId && it.status.isManuallyRefreshable()
        }
    }

    suspend fun activeAccounts(): List<ProviderAccount> =
        providerAccountDao.listAll()
            .map { it.toDomain() }
            .filter { it.status == AccountStatus.Active }

    suspend fun manuallyRefreshableAccounts(): List<ProviderAccount> =
        providerAccountDao.listAll()
            .map { it.toDomain() }
            .filter { it.status.isManuallyRefreshable() }
}

private fun AccountStatus.isManuallyRefreshable(): Boolean =
    this == AccountStatus.Active || this == AccountStatus.NeedsReauth
