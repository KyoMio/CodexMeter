package com.kmnexus.codexmeter.providers.cursor.dto

import kotlinx.serialization.Serializable

@Serializable
data class CursorUsageResponseDto(
    val individualUsage: IndividualUsage? = null,
    val membershipType: String? = null,
    val isUnlimited: Boolean? = null,
)

@Serializable
data class IndividualUsage(
    val plan: CursorUsageBucket? = null,
    val onDemand: CursorUsageBucket? = null,
    val overall: CursorUsageBucket? = null,
)

@Serializable
data class CursorUsageBucket(
    val enabled: Boolean? = null,
    val used: Int? = null,
    val limit: Int? = null,
    val remaining: Int? = null,
    val totalPercentUsed: Double? = null,
    val autoPercentUsed: Double? = null,
    val apiPercentUsed: Double? = null,
)
