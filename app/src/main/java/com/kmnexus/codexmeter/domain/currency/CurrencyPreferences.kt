package com.kmnexus.codexmeter.domain.currency

data class CurrencyPreferences(
    val targetCurrency: String = DEFAULT_TARGET_CURRENCY,
) {
    companion object {
        const val DEFAULT_TARGET_CURRENCY = "USD"

        val SUPPORTED_TARGET_CURRENCIES = listOf("USD", "CNY", "EUR", "GBP", "JPY")
    }
}

interface CurrencyPreferenceReader {
    suspend fun currencyPreferences(): CurrencyPreferences
}

interface CurrencyPreferenceStore : CurrencyPreferenceReader {
    suspend fun updateCurrencyPreferences(preferences: CurrencyPreferences)
}
