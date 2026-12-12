package com.kmnexus.codexmeter.providers.antigravity

/**
 * Production `retrieveUserQuotaSummary` fixtures captured on 2026-12-12 (GitHub issue #16),
 * shared by the network client tests and the summary mapping tests so both suites exercise
 * the exact same payload.
 *
 * The server version-gates the Gemini group behind the hub user agent: `antigravity/hub/2.15`
 * and older receive only the Claude/GPT group, `antigravity/hub/2.18+` receives both groups.
 * In both captures the full Claude/GPT summary buckets carry no resetTime; when the upstream
 * summary starts carrying one after actual usage was not observed, so that behavior is
 * unverified rather than a confirmed rule.
 *
 * Values are sanitized; the raw responses are not committed per the zero-plaintext rule in
 * RULES.md §5.
 */
object AntigravityTestFixtures {
    /** hub/2.9.1 production shape behind issue #16: Claude/GPT group only, no Gemini at all. */
    val legacyHubSummary: String by lazy { loadFixture("antigravity/retrieve-quota-summary-legacy-hub.json") }

    /** hub/2.39.0 production shape: Gemini group with real fractions/resetTimes plus full Claude/GPT. */
    val gemini4Summary: String by lazy { loadFixture("antigravity/retrieve-quota-summary-gemini4.json") }

    private fun loadFixture(resourceName: String): String {
        val stream = requireNotNull(javaClass.getResourceAsStream("/$resourceName")) {
            "Missing test fixture resource: $resourceName"
        }
        return stream.use { input -> input.readBytes().decodeToString() }
    }
}
