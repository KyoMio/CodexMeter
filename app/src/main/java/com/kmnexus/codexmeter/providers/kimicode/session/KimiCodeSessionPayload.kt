package com.kmnexus.codexmeter.providers.kimicode.session

import kotlinx.serialization.Serializable

@Serializable
data class KimiCodeSessionPayload(
    val apiKey: String,
    val apiBaseUrl: String? = null,
)
