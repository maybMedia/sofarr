package dev.sofarr.tv.ui

import kotlin.math.ceil
import kotlin.math.floor

/** Complete rows only: no scroll viewport can crop a card or its focus outline. */
internal data class CatalogLayout(val columns: Int, val rows: Int, val cardWidth: Float, val cardHeight: Float, val metadataHeight: Float) {
    val pageSize get() = columns * rows
    companion object {
        const val PADDING = 6f
        const val GAP = 12f
        fun fit(width: Float, height: Float, fontScale: Float = 1f): CatalogLayout {
            require(width >= 1 && height >= 1 && fontScale > 0)
            val availableWidth = (width - 2 * PADDING).coerceAtLeast(1f)
            val availableHeight = (height - 2 * PADDING).coerceAtLeast(1f)
            val columns = floor((availableWidth + GAP) / (110 * fontScale.coerceAtLeast(1f) + GAP)).toInt().coerceIn(1, 10)
            val cardWidth = (availableWidth - GAP * (columns - 1)) / columns
            val metadata = ceil(40 * fontScale + 16)
            val idealHeight = cardWidth * 9 / 16 + metadata
            val rows = floor((availableHeight + GAP) / (idealHeight + GAP)).toInt().coerceIn(1, 4)
            val cardHeight = idealHeight.coerceAtMost(availableHeight)
            return CatalogLayout(columns, rows, cardWidth, cardHeight, metadata.coerceAtMost(cardHeight))
        }
    }
}
