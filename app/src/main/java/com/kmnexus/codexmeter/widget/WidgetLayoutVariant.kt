package com.kmnexus.codexmeter.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

enum class WidgetLayoutVariant(
    val referenceSize: DpSize,
    val fieldCapacity: Int,
) {
    ThreeByOne(DpSize(width = 180.dp, height = 60.dp), fieldCapacity = 1),
    FourByOne(DpSize(width = 300.dp, height = 60.dp), fieldCapacity = 2),
    ThreeByTwo(DpSize(width = 180.dp, height = 150.dp), fieldCapacity = 3),
    FourByTwo(DpSize(width = 300.dp, height = 150.dp), fieldCapacity = 4);

    companion object {
        val referenceSizes: Set<DpSize> = entries.map { it.referenceSize }.toSet()

        private val WIDE_THRESHOLD = 250.dp
        private val TALL_THRESHOLD = 110.dp

        fun fromSize(size: DpSize): WidgetLayoutVariant {
            val wide = size.width >= WIDE_THRESHOLD
            val tall = size.height >= TALL_THRESHOLD
            return when {
                wide && tall -> FourByTwo
                wide && !tall -> FourByOne
                !wide && tall -> ThreeByTwo
                else -> ThreeByOne
            }
        }
    }
}
