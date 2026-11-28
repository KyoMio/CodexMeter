package com.kmnexus.codexmeter.providers.antigravity.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class AntigravityQuotaSummaryDto(
    val code: JsonElement? = null,
    val response: SummaryPayload? = null,
    val summary: SummaryPayload? = null,
    val description: String? = null,
    val groups: List<QuotaGroup> = emptyList(),
) {
    fun payload(): SummaryPayload =
        response ?: summary ?: SummaryPayload(description = description, groups = groups)

    fun hasKnownQuotaSummary(): Boolean =
        payload().groups.any { group ->
            group.buckets.any { bucket ->
                bucket.disabled != true && (
                    bucket.remainingFractionOrNull() != null ||
                        !bucket.resetTime.isNullOrBlank() ||
                        !bucket.window.isNullOrBlank() ||
                        !bucket.bucketId.isNullOrBlank() ||
                        !bucket.id.isNullOrBlank()
                    )
            }
        }

    @Serializable
    data class SummaryPayload(
        val description: String? = null,
        val groups: List<QuotaGroup> = emptyList(),
    )

    @Serializable
    data class QuotaGroup(
        val displayName: String? = null,
        val name: String? = null,
        val description: String? = null,
        val buckets: List<QuotaSummaryBucket> = emptyList(),
    )

    @Serializable
    data class QuotaSummaryBucket(
        val bucketId: String? = null,
        val id: String? = null,
        val displayName: String? = null,
        val name: String? = null,
        val remainingFraction: Double? = null,
        val remaining: Remaining? = null,
        val resetTime: String? = null,
        val description: String? = null,
        val disabled: Boolean? = null,
        val window: String? = null,
    ) {
        fun remainingFractionOrNull(): Double? = remainingFraction ?: remaining?.remainingFraction

        @Serializable
        data class Remaining(val remainingFraction: Double? = null)
    }
}
