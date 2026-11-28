package com.kmnexus.codexmeter.domain.theme

fun resolveDarkAppearance(mode: ThemeMode, systemDark: Boolean): Boolean =
    when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
