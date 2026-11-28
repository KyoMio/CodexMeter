package com.kmnexus.codexmeter.domain.currency

import com.kmnexus.codexmeter.domain.quota.QuotaWindow
import com.kmnexus.codexmeter.domain.quota.QuotaWindowDisplayKind

fun QuotaWindow.withConvertedBalance(
    targetCurrency: String,
    rates: ExchangeRates?,
): QuotaWindow {
    if (rates == null) return this
    if (displayKind != QuotaWindowDisplayKind.Balance) return this
    if (balanceCurrency?.uppercase() == targetCurrency.uppercase()) return this
    val amount = balanceAmount?.toDoubleOrNull() ?: return this
    val converted = CurrencyConverter.convert(amount, balanceCurrency, targetCurrency, rates) ?: return this
    return copy(
        balanceAmount = String.format(java.util.Locale.US, "%.2f", converted),
        balanceCurrency = targetCurrency.uppercase(),
        originalBalanceAmount = balanceAmount,
        originalBalanceCurrency = balanceCurrency,
    )
}
