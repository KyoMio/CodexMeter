package com.kmnexus.codexmeter.widget

const val WIDGET_MAX_FIELDS = 4

data class WidgetQuotaConfiguration(
    val providerId: String? = null,
    val localAccountId: String? = null,
    val selectedWindowIds: List<String> = emptyList(),
) {
    val hasAccountOverride: Boolean
        get() = !providerId.isNullOrBlank() && !localAccountId.isNullOrBlank()

    val isDefault: Boolean
        get() = providerId.isNullOrBlank() && localAccountId.isNullOrBlank() && selectedWindowIds.isEmpty()

    fun accountMatches(providerId: String, localAccountId: String): Boolean =
        this.providerId == providerId && this.localAccountId == localAccountId
}

internal enum class WidgetConfigurationSection {
    Account,
    DisplayFields,
}

fun interface WidgetQuotaStateLoader {
    suspend fun loadWidgetQuotaState(configuration: WidgetQuotaConfiguration): WidgetQuotaState
}
