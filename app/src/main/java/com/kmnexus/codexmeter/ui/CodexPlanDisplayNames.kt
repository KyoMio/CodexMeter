package com.kmnexus.codexmeter.ui

import com.kmnexus.codexmeter.domain.model.ProviderId
import com.kmnexus.codexmeter.providers.ProviderRegistry
import java.util.Locale

fun providerPlanDisplayName(providerId: ProviderId, planType: String?): String? {
    val raw = planType?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when (providerId) {
        ProviderRegistry.CODEX -> codexPlanDisplayName(raw)
        ProviderRegistry.CURSOR -> cursorPlanDisplayName(raw)
        ProviderRegistry.ZAI -> raw.replaceFirstChar { it.titlecase(Locale.ROOT) }
        else -> raw
    }
}

internal fun codexPlanDisplayName(planType: String?): String? {
    val raw = planType?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when (raw.lowercase(Locale.ROOT)) {
        "pro" -> "Pro 20x"
        "prolite", "pro_lite", "pro-lite", "pro lite" -> "Pro 5x"
        else -> raw.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }
}

private fun cursorPlanDisplayName(raw: String): String =
    when (raw.lowercase(Locale.ROOT)) {
        "enterprise" -> "Cursor Enterprise"
        "pro" -> "Cursor Pro"
        "hobby" -> "Cursor Hobby"
        "team" -> "Cursor Team"
        else -> "Cursor " + raw.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }
