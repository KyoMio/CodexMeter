package com.kmnexus.codexmeter.providers.grok.session

import kotlinx.serialization.Serializable

@Serializable
data class GrokSessionPayload(
    val accessToken: String,
    val refreshToken: String,
    val idToken: String? = null,
    val tokenExpiresAtEpochSeconds: Long? = null,
    val tokenEndpoint: String? = null,
    val accountId: String? = null,
    val email: String? = null,
    val lastRefreshEpochSeconds: Long? = null,
) {
    override fun toString(): String =
        "GrokSessionPayload(" +
            "accessToken=[REDACTED], " +
            "refreshToken=[REDACTED], " +
            "idToken=[REDACTED], " +
            "tokenExpiresAtEpochSeconds=$tokenExpiresAtEpochSeconds, " +
            "tokenEndpoint=$tokenEndpoint, " +
            "accountId=[REDACTED], " +
            "email=[REDACTED], " +
            "lastRefreshEpochSeconds=$lastRefreshEpochSeconds" +
            ")"
}
