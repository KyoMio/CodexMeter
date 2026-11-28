package com.kmnexus.codexmeter.domain.quota

import com.kmnexus.codexmeter.domain.model.LocalAccountId
import com.kmnexus.codexmeter.domain.model.ProviderAccountId
import com.kmnexus.codexmeter.domain.model.ProviderId
import com.kmnexus.codexmeter.domain.model.QuotaWindowId
import com.kmnexus.codexmeter.domain.model.SnapshotId
import java.time.Instant

enum class QuotaWindowAvailability {
    Available,
    Depleted,
    Missing,
    DecodeFailed,
    Unsupported,
    ;

    val isPresentable: Boolean
        get() = this == Available || this == Depleted
}

enum class QuotaSnapshotSource {
    DeviceCodeLogin,
    OAuthWebView,
    AuthJsonImport,
    BackgroundRefresh,
    ManualRefresh,
    WidgetRefresh,
    AppOpenRefresh,
    ApiKeyImport,
    CookieAuth,
    OAuthPkceLogin,
}

enum class QuotaWindowDisplayKind {
    Percent,
    Balance,
    UsageCount,
    MultiModelFraction,
}

data class QuotaModelBucket(
    val modelId: String,
    val displayName: String,
    val remainingFraction: Double,
    val resetAt: Instant?,
)

data class QuotaWindow(
    val windowId: QuotaWindowId,
    val titleKey: String,
    val usedPercent: Int?,
    val resetAt: Instant?,
    val limitWindowSeconds: Int?,
    val isPrimaryCandidate: Boolean,
    val availability: QuotaWindowAvailability,
    val displayKind: QuotaWindowDisplayKind = QuotaWindowDisplayKind.Percent,
    val balanceAmount: String? = null,
    val balanceCurrency: String? = null,
    val originalBalanceAmount: String? = null,
    val originalBalanceCurrency: String? = null,
    val grantedBalance: String? = null,
    val toppedUpBalance: String? = null,
    val usedCount: Int? = null,
    val limitCount: Int? = null,
    val subLabel: String? = null,
    val modelBuckets: List<QuotaModelBucket> = emptyList(),
    val usesModelBucketSum: Boolean = false,
) {
    val remainingPercent: Int? = usedPercent?.let { 100 - it.coerceIn(0, 100) }
    val displayPercent: Int? = remainingPercent
}

data class QuotaSnapshot(
    val snapshotId: SnapshotId,
    val providerId: ProviderId,
    val localAccountId: LocalAccountId,
    val providerAccountId: ProviderAccountId?,
    val fetchedAt: Instant,
    val source: QuotaSnapshotSource,
    val planType: String?,
    val windows: List<QuotaWindow>,
    val credits: Credits?,
    val responseDigest: String?,
)

data class Credits(
    val hasCredits: Boolean,
    val unlimited: Boolean,
    val balance: Double?,
)

fun QuotaWindow.hasDisplayableValue(): Boolean =
    availability.isPresentable && when (displayKind) {
        QuotaWindowDisplayKind.Balance -> !balanceAmount.isNullOrBlank()
        QuotaWindowDisplayKind.UsageCount ->
            displayPercent != null || (usedCount != null && limitCount != null)
        QuotaWindowDisplayKind.Percent,
        QuotaWindowDisplayKind.MultiModelFraction, -> displayPercent != null
    }

internal fun QuotaWindow.canAlert(): Boolean = when {
    !availability.isPresentable -> false
    displayKind == QuotaWindowDisplayKind.Balance -> {
        val amount = balanceAmount?.toDoubleOrNull() ?: 0.0
        amount > 0.0
    }
    displayKind == QuotaWindowDisplayKind.UsageCount -> {
        usedCount != null && limitCount != null && usedCount > 0
    }
    else -> usedPercent in 0..100 && resetAt != null
}
