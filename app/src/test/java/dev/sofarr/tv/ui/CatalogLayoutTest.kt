package dev.sofarr.tv.ui

import org.junit.Assert.*
import org.junit.Test

class CatalogLayoutTest {
    @Test fun `TV library and search fit at least fourteen complete cards`() {
        for (height in listOf(270f, 342f)) {
            val layout = CatalogLayout.fit(896f, height)
            assertTrue(layout.pageSize >= 14)
            assertTrue(layout.cardHeight >= layout.metadataHeight + 60)
        }
    }
    @Test fun `all rows and focus gutters remain inside the viewport across TV sizes and font scales`() {
        for (width in listOf(640f, 896f, 1216f)) for (height in listOf(200f, 270f, 342f, 500f)) for (scale in listOf(1f, 1.15f, 1.3f)) {
            val layout = CatalogLayout.fit(width, height, scale)
            assertTrue(layout.columns * layout.cardWidth + (layout.columns - 1) * CatalogLayout.GAP + 2 * CatalogLayout.PADDING <= width + 0.01f)
            assertTrue(layout.rows * layout.cardHeight + (layout.rows - 1) * CatalogLayout.GAP + 2 * CatalogLayout.PADDING <= height + 0.01f)
        }
    }
}
