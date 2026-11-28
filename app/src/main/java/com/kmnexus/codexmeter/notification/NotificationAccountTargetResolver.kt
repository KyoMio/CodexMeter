package com.kmnexus.codexmeter.notification

import com.kmnexus.codexmeter.data.local.dao.ProviderAccountDao
import com.kmnexus.codexmeter.data.preferences.CurrentAccountSelection
import com.kmnexus.codexmeter.data.preferences.CurrentAccountReader
import com.kmnexus.codexmeter.domain.model.AccountStatus
import com.kmnexus.codexmeter.domain.settings.NotificationPreferenceReader

class NotificationAccountTargetResolver(
    private val notificationPreferenceReader: NotificationPreferenceReader,
    private val providerAccountDao: ProviderAccountDao,
    private val currentAccountReader: CurrentAccountReader,
) {
    suspend fun resolveTargetSelection(): CurrentAccountSelection? {
        val pinned = notificationPreferenceReader.notificationPreferences().persistentNotificationAccount
        if (pinned != null) {
            val pinnedLive = providerAccountDao.getById(pinned.localAccountId.value)
                ?.takeIf {
                    it.providerId == pinned.providerId.value &&
                        !it.status.equals(AccountStatus.Deleted.name, ignoreCase = true)
                }
            if (pinnedLive != null) {
                return CurrentAccountSelection(
                    providerId = pinned.providerId,
                    localAccountId = pinned.localAccountId,
                )
            }
        }
        return currentAccountReader.currentAccountSelection()
    }
}
