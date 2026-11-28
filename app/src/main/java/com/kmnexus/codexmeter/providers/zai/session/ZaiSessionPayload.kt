package com.kmnexus.codexmeter.providers.zai.session

import kotlinx.serialization.Serializable

@Serializable
data class ZaiSessionPayload(
    val apiKey: String,
    val accountId: String? = null,
    val apiBaseUrl: String? = null,
)
