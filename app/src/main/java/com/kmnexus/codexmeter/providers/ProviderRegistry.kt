package com.kmnexus.codexmeter.providers

import com.kmnexus.codexmeter.domain.model.ProviderId

object ProviderRegistry {
    val CODEX = ProviderId("codex")
    val DEEPSEEK = ProviderId("deepseek")
    val GROK = ProviderId("grok")
    val ZAI = ProviderId("zai")
    val MINIMAX = ProviderId("minimax")
    val CURSOR = ProviderId("cursor")
    val KIMI = ProviderId("kimi")
    val KIMI_CODE = ProviderId("kimi_code")
    val CLAUDE = ProviderId("claude")
    val ANTIGRAVITY = ProviderId("antigravity")
    val ZAI_BALANCE = ProviderId("zai_balance")

    val all: List<ProviderConfig> = listOf(
        ProviderConfig(
            providerId = ANTIGRAVITY,
            displayName = "Antigravity",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_antigravity,
            authKind = ProviderAuthKind.OAuthPkceLogin,
            supportsBalance = false,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
        ProviderConfig(
            providerId = CLAUDE,
            displayName = "Claude",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_claude,
            authKind = ProviderAuthKind.OAuthPkceLogin,
            supportsBalance = false,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
        ProviderConfig(
            providerId = CODEX,
            displayName = "Codex",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_codex,
            authKind = ProviderAuthKind.OAuthWebView,
            supportsBalance = false,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = true,
        ),
        ProviderConfig(
            providerId = CURSOR,
            displayName = "Cursor",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_cursor,
            authKind = ProviderAuthKind.CookieAuth,
            supportsBalance = false,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
        ProviderConfig(
            providerId = DEEPSEEK,
            displayName = "DeepSeek",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_deepseek,
            authKind = ProviderAuthKind.ApiKeyImport,
            supportsBalance = true,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
        ProviderConfig(
            providerId = GROK,
            displayName = "Grok",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_grok,
            authKind = ProviderAuthKind.DeviceCodeLogin,
            supportsBalance = false,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
        ProviderConfig(
            providerId = KIMI,
            displayName = "Kimi",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_kimi,
            authKind = ProviderAuthKind.CookieAuth,
            supportsBalance = false,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
        ProviderConfig(
            providerId = KIMI_CODE,
            displayName = "Kimi Code API",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_kimi,
            authKind = ProviderAuthKind.ApiKeyImport,
            supportsBalance = false,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
        ProviderConfig(
            providerId = MINIMAX,
            displayName = "MiniMax",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_minimax,
            authKind = ProviderAuthKind.ApiKeyImport,
            supportsBalance = false,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
        ProviderConfig(
            providerId = ZAI_BALANCE,
            displayName = "z.ai API",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_zai,
            authKind = ProviderAuthKind.ApiKeyImport,
            supportsBalance = true,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
        ProviderConfig(
            providerId = ZAI,
            displayName = "z.ai Coding Plan",
            iconResId = com.kmnexus.codexmeter.R.drawable.ic_brand_zai,
            authKind = ProviderAuthKind.ApiKeyImport,
            supportsBalance = false,
            supportsRefill = false,
            supportsInviteLimitSnooping = false,
            isDefault = false,
        ),
    )

    fun configFor(providerId: ProviderId): ProviderConfig =
        all.first { it.providerId == providerId }

    @androidx.annotation.DrawableRes
    fun iconFor(providerId: ProviderId): Int? =
        all.firstOrNull { it.providerId == providerId }?.iconResId

    fun displayNameFor(providerId: ProviderId): String =
        all.firstOrNull { it.providerId == providerId }?.displayName ?: providerId.value

    fun defaultProvider(): ProviderConfig = all.first { it.isDefault }
}

enum class ProviderAuthKind {
    OAuthWebView,
    ApiKeyImport,
    CookieAuth,
    OAuthPkceLogin,
    DeviceCodeLogin,
}

data class ProviderConfig(
    val providerId: ProviderId,
    val displayName: String,
    @androidx.annotation.DrawableRes val iconResId: Int,
    val authKind: ProviderAuthKind,
    val supportsBalance: Boolean,
    val supportsRefill: Boolean,
    val supportsInviteLimitSnooping: Boolean,
    val isDefault: Boolean,
)
