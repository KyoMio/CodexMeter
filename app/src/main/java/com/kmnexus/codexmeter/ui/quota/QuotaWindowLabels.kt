package com.kmnexus.codexmeter.ui.quota

import androidx.annotation.StringRes
import com.kmnexus.codexmeter.R

fun formatProviderBalance(amount: String?, currency: String?): String? {
    if (amount.isNullOrBlank()) return null
    val symbol = currencySymbol(currency)
    return "$symbol$amount"
}

fun currencySymbol(currency: String?): String = when (currency?.uppercase()) {
    "CNY", "RMB" -> "¥"
    "USD" -> "$"
    "EUR" -> "€"
    "GBP" -> "£"
    "JPY" -> "JP¥"
    null, "" -> ""
    else -> "$currency "
}

private val POSITIONAL_WINDOW_IDS = setOf("five_hour", "weekly")

private const val FIVE_HOUR_SECONDS = 5 * 60 * 60
private const val DAY_SECONDS = 24 * 60 * 60
private const val WEEK_SECONDS = 7 * DAY_SECONDS

@StringRes
fun quotaWindowLabelRes(windowId: String, limitWindowSeconds: Int? = null): Int {
    if (windowId == "kimi_weekly_window") return R.string.window_label_cycle
    if (windowId == "kimi_rate_window") {
        return limitWindowSeconds?.let(::windowDurationLabelRes) ?: R.string.window_label_cycle
    }
    if (windowId == "kimi_code_rate") {
        return limitWindowSeconds?.let(::windowDurationLabelRes) ?: R.string.window_label_cycle
    }
    if (windowId in POSITIONAL_WINDOW_IDS) {
        return limitWindowSeconds?.let(::windowDurationLabelRes) ?: R.string.window_label_generic
    }
    return providerNamedLabelRes(windowId)
}

@StringRes
private fun windowDurationLabelRes(limitWindowSeconds: Int): Int? = when (limitWindowSeconds) {
    FIVE_HOUR_SECONDS -> R.string.account_quota_five_hour_label
    DAY_SECONDS -> R.string.window_label_daily
    WEEK_SECONDS -> R.string.account_quota_weekly_label
    else -> null
}

@StringRes
private fun providerNamedLabelRes(windowId: String): Int = when (windowId) {
    "zai_5h_window", "claude_5h_window", "minimax_interval" ->
        R.string.account_quota_five_hour_label
    "zai_weekly_window", "minimax_weekly" -> R.string.account_quota_weekly_label
    "claude_extra_usage" -> R.string.window_label_extra_usage
    "balance" -> R.string.window_label_balance
    "cursor_plan" -> R.string.window_label_plan
    "cursor_on_demand" -> R.string.window_label_on_demand
    "minimax_interval" -> R.string.window_label_interval
    "kimi_daily_window" -> R.string.window_label_daily
    "monthly", "kimi_monthly_window" -> R.string.window_label_monthly
    "kimi_code_5h" -> R.string.account_quota_five_hour_label
    "kimi_code_7d" -> R.string.account_quota_weekly_label
    "kimi_code_month_total" -> R.string.window_label_monthly
    "kimi_code_usage" -> R.string.window_label_cycle
    "claude_7d_window" -> R.string.window_label_7d
    "claude_7d_opus_window" -> R.string.window_label_7d_opus
    "claude_7d_sonnet_window" -> R.string.window_label_7d_sonnet
    "antigravity_overview_window" -> R.string.window_label_overview
    "antigravity_gemini_window" -> R.string.window_label_family_gemini
    "antigravity_claude_gpt_window" -> R.string.window_label_family_claude_gpt
    "antigravity_gemini_5h_window" -> R.string.window_label_family_gemini_5h
    "antigravity_gemini_weekly_window" -> R.string.window_label_family_gemini_weekly
    "antigravity_gemini_cycle_window" -> R.string.window_label_family_gemini_cycle
    "antigravity_claude_gpt_5h_window" -> R.string.window_label_family_claude_gpt_5h
    "antigravity_claude_gpt_weekly_window" -> R.string.window_label_family_claude_gpt_weekly
    "antigravity_claude_gpt_cycle_window" -> R.string.window_label_family_claude_gpt_cycle
    else -> when {
        windowId.contains("time_limit", ignoreCase = true) ||
            windowId.contains("mcp", ignoreCase = true) -> R.string.window_label_mcp
        else -> R.string.window_label_generic
    }
}
