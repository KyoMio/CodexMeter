package com.kmnexus.codexmeter.providers.kimicode.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class KimiCodeUsageResponseDto(
    val usage: UsageDetailDto? = null,
    val usages: RatioPoolDto? = null,
    val limits: List<LimitDto> = emptyList(),
) {
    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    data class UsageDetailDto(
        val limit: JsonPrimitive? = null,
        val used: JsonPrimitive? = null,
        val remaining: JsonPrimitive? = null,
        @JsonNames("resetAt", "reset_time", "reset_at")
        val resetTime: String? = null,
    )

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    data class RatioDto(
        @SerialName("used_ratio") val usedRatio: Double? = null,
        @SerialName("reset_time")
        @JsonNames("resetAt", "reset_at")
        val resetTime: String? = null,
    )

    @Serializable
    data class RatioPoolDto(
        @SerialName("limit_5h") val limit5h: RatioDto? = null,
        @SerialName("limit_7d") val limit7d: RatioDto? = null,
        @SerialName("limit_month_total") val limitMonthTotal: RatioDto? = null,
    )

    @Serializable
    data class LimitDto(
        val window: WindowDto? = null,
        val detail: UsageDetailDto? = null,
    )

    @Serializable
    data class WindowDto(
        val duration: Int? = null,
        val timeUnit: String? = null,
    )
}
