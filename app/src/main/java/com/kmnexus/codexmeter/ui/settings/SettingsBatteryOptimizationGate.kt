package com.kmnexus.codexmeter.ui.settings

object SettingsBatteryOptimizationGate {
    fun shouldOfferExemption(
        batteryOptimizationIgnored: Boolean?,
        backgroundRefreshEnabled: Boolean,
    ): Boolean =
        backgroundRefreshEnabled && batteryOptimizationIgnored == false
}
