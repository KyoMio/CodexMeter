package com.kmnexus.codexmeter.providers.minimax.session

import kotlinx.serialization.Serializable

@Serializable
data class MiniMaxSessionPayload(
    val apiKey: String,
    val apiBaseUrl: String? = null,
)
