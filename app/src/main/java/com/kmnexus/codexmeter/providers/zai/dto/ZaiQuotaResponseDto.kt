package com.kmnexus.codexmeter.providers.zai.dto

import kotlinx.serialization.Serializable

@Serializable
data class ZaiQuotaResponseDto(
    val code: Int? = null,
    val msg: String? = null,
    val success: Boolean? = null,
    val data: QuotaData? = null,
) {
    @Serializable
    data class QuotaData(
        val limits: List<LimitItem> = emptyList(),
        val planName: String? = null,
        val level: String? = null,
    )

    @Serializable
    data class LimitItem(
        val type: String? = null,
        val unit: Int? = null,        // 1=days, 3=hours, 5=minutes, 6=weeks
        val number: Int? = null,
        val usage: Int? = null,
        val currentValue: Int? = null,
        val remaining: Int? = null,
        val percentage: Double? = null,
        val nextResetTime: Long? = null,
    )

    val isSuccess: Boolean
        get() = success == true || code == 200 || code == 0
}
