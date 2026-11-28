package com.kmnexus.codexmeter.widget

import java.time.Instant

enum class WidgetQuotaStatus {
    NoAccount,
    Fresh,
    PossiblyStale,
    Expired,
    AuthRequired,
    ErrorWithLastKnownGood,
    NoData,
}

enum class WidgetQuotaTone {
    Neutral,
    Success,
    Warning,
    Danger,
}

enum class WidgetClickTarget {
    Home,
    AddAccount,
}

data class WidgetField(
    val windowId: String,
    val isBalance: Boolean,
    val percent: Int?,
    val balanceAmount: String?,
    val balanceCurrency: String?,
    val resetAt: Instant?,
    val tone: WidgetQuotaTone,
    val limitWindowSeconds: Int? = null,
)

data class WidgetQuotaState(
    val status: WidgetQuotaStatus,
    val providerName: String,
    val providerId: String?,
    val localAccountId: String?,
    val accountName: String?,
    val tone: WidgetQuotaTone,
    val clickTarget: WidgetClickTarget,
    val fields: List<WidgetField> = emptyList(),
    val isUnconfigured: Boolean = false,
    val hasAccounts: Boolean = true,
    @get:androidx.annotation.DrawableRes val providerIconRes: Int? = null,
)
