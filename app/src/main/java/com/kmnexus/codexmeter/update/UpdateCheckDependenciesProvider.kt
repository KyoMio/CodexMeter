package com.kmnexus.codexmeter.update

import com.kmnexus.codexmeter.domain.update.AppUpdateCheckUseCase
import com.kmnexus.codexmeter.domain.update.AppUpdateNotifier
import com.kmnexus.codexmeter.domain.update.UpdatePreferenceStore

interface UpdateCheckDependenciesProvider {
    val appUpdateCheck: AppUpdateCheckUseCase
    val updatePreferenceStore: UpdatePreferenceStore
    val appUpdateNotifier: AppUpdateNotifier
    val currentVersionName: String
}
