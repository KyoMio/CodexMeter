package com.kmnexus.codexmeter.providers.claude.dto

import kotlinx.serialization.Serializable

@Serializable
data class ClaudeUsageResponseDto(
    val five_hour: Window? = null,
    val seven_day: Window? = null,
    val seven_day_opus: Window? = null,
    val seven_day_sonnet: Window? = null,
    val extra_usage: ExtraUsage? = null,
) {
    @Serializable
    data class Window(
        val utilization: Double? = null,
        val resets_at: String? = null,
    )

    @Serializable
    data class ExtraUsage(
        val is_enabled: Boolean? = null,
        val monthly_limit: Double? = null,
        val used_credits: Double? = null,
        val utilization: Double? = null,
        val currency: String? = null,
    )
}
