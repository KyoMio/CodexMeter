package com.kmnexus.codexmeter.providers.antigravity.dto

import kotlinx.serialization.Serializable

@Serializable
data class AntigravityQuotaResponseDto(
    val tier: String? = null,
    val buckets: List<QuotaBucket> = emptyList(),
) {
    @Serializable
    data class QuotaBucket(
        val modelId: String? = null,
        val remainingFraction: Double? = null,
        val resetTime: String? = null,
    )
}
