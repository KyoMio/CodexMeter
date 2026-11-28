package com.kmnexus.codexmeter.providers.zaibalance.dto

import kotlinx.serialization.Serializable

@Serializable
data class ZaiBalanceResponseDto(
    val code: Int? = null,
    val success: Boolean? = null,
    val availableBalance: Double? = null,
)
