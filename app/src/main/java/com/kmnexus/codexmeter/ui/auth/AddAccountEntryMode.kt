package com.kmnexus.codexmeter.ui.auth

import com.kmnexus.codexmeter.domain.model.LocalAccountId
import com.kmnexus.codexmeter.domain.model.ProviderId

sealed class AddAccountEntryMode {
    data object ProviderSelection : AddAccountEntryMode()

    data object LoginToCodex : AddAccountEntryMode()

    data class CodexRelogin(
        val expectedProviderAccountId: String?,
        val reloginAccountId: LocalAccountId? = null,
    ) : AddAccountEntryMode()

    data class ApiKeyInput(
        val providerId: ProviderId,
        val reloginAccountId: LocalAccountId? = null,
    ) : AddAccountEntryMode()

    data class WebViewCookieAuth(
        val providerId: ProviderId,
        val reloginAccountId: LocalAccountId? = null,
    ) : AddAccountEntryMode()

    data class WebViewOAuthPkce(
        val providerId: ProviderId,
        val reloginAccountId: LocalAccountId? = null,
    ) : AddAccountEntryMode()

    data class DeviceCodeLogin(
        val providerId: ProviderId,
        val reloginAccountId: LocalAccountId? = null,
        val expectedProviderAccountId: String? = null,
    ) : AddAccountEntryMode()

    val routeValue: String
        get() = when (this) {
            is ProviderSelection -> "select"
            is LoginToCodex -> "login"
            is CodexRelogin -> "codexrelogin:${expectedProviderAccountId.orEmpty()}".withReloginSuffix(reloginAccountId)
            is ApiKeyInput -> "apikey:${providerId.value}".withReloginSuffix(reloginAccountId)
            is WebViewCookieAuth -> "cookie:${providerId.value}".withReloginSuffix(reloginAccountId)
            is WebViewOAuthPkce -> "pkce:${providerId.value}".withReloginSuffix(reloginAccountId)
            is DeviceCodeLogin -> "devicecode:${providerId.value}"
                .withReloginSuffix(reloginAccountId)
                .withExpectedAccountSuffix(expectedProviderAccountId)
        }

    companion object {
        val Choose: AddAccountEntryMode get() = ProviderSelection

        private fun String.withReloginSuffix(reloginAccountId: LocalAccountId?): String =
            if (reloginAccountId == null) this else "$this:${reloginAccountId.value}"

        private fun String.withExpectedAccountSuffix(expectedProviderAccountId: String?): String =
            if (expectedProviderAccountId.isNullOrBlank()) this else "$this:$expectedProviderAccountId"

        fun fromRouteValue(routeValue: String?): AddAccountEntryMode {
            if (routeValue == null) return ProviderSelection
            return when {
                routeValue == "select" -> ProviderSelection
                routeValue == "login" -> LoginToCodex
                routeValue.startsWith("codexrelogin:") -> {
                    val segments = routeValue.removePrefix("codexrelogin:").split(":", limit = 2)
                    CodexRelogin(
                        expectedProviderAccountId = segments[0].takeIf { it.isNotBlank() },
                        reloginAccountId = segments.getOrNull(1)?.takeIf { it.isNotBlank() }?.let(::LocalAccountId),
                    )
                }
                routeValue.startsWith("apikey:") ->
                    routeValue.removePrefix("apikey:").splitProviderAndRelogin { providerId, relogin ->
                        ApiKeyInput(providerId, relogin)
                    }
                routeValue.startsWith("cookie:") ->
                    routeValue.removePrefix("cookie:").splitProviderAndRelogin { providerId, relogin ->
                        WebViewCookieAuth(providerId, relogin)
                    }
                routeValue.startsWith("pkce:") ->
                    routeValue.removePrefix("pkce:").splitProviderAndRelogin { providerId, relogin ->
                        WebViewOAuthPkce(providerId, relogin)
                    }
                routeValue.startsWith("devicecode:") ->
                    routeValue.removePrefix("devicecode:").splitDeviceCodeRoute()
                else -> ProviderSelection
            }
        }

        private fun String.splitDeviceCodeRoute(): AddAccountEntryMode {
            val parts = split(":", limit = 3)
            val relogin = parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.let(::LocalAccountId)
            val expectedProviderAccountId = parts.getOrNull(2)?.takeIf { it.isNotBlank() }
            return DeviceCodeLogin(
                providerId = ProviderId(parts[0]),
                reloginAccountId = relogin,
                expectedProviderAccountId = expectedProviderAccountId,
            )
        }

        private inline fun String.splitProviderAndRelogin(
            build: (ProviderId, LocalAccountId?) -> AddAccountEntryMode,
        ): AddAccountEntryMode {
            val parts = split(":", limit = 2)
            val relogin = parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.let(::LocalAccountId)
            return build(ProviderId(parts[0]), relogin)
        }
    }
}
