package dev.sessiontap.android.ui.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaneViewLayoutTest {
    @Test
    fun tallPaneAtLiveBottomUsesSingleLivePass() {
        // 83-row zoomed pane on a 50-row viewport (lineH = 20, viewH = 1000)
        val layout = paneVerticalLayout(rows = 83, scrollbackRows = 10, lineH = 20f, viewH = 1000f, scrollPx = 0f)
        assertEquals((83 + 10) * 20f - 1000f, layout.maxScroll, 0.01f)
        assertEquals(0, layout.rowsUp)
        assertEquals(-33 * 20f, layout.top, 0.01f)
        assertEquals(listOf(RenderSlice(topRow = 0, offsetY = 0f, clipHeight = null)), layout.slices)
    }

    @Test
    fun splitPaneWithScrollbackSplitsScrollbackAndLivePasses() {
        // 41-row split pane on a 50-row viewport with 10 lines of scrollback
        val layout = paneVerticalLayout(rows = 41, scrollbackRows = 10, lineH = 20f, viewH = 1000f, scrollPx = 0f)
        // Only 1 row of scrollback sits above the viewport
        assertEquals(20f, layout.maxScroll, 0.01f)
        assertEquals(9, layout.rowsUp)
        assertEquals(0f, layout.top, 0.01f)
        assertEquals(
            listOf(
                RenderSlice(topRow = -9, offsetY = 0f, clipHeight = 9 * 20f),
                RenderSlice(topRow = 0, offsetY = 9 * 20f, clipHeight = null),
            ),
            layout.slices,
        )
    }

    @Test
    fun fitToWidthWithMoreVisibleRowsThanPaneHeightTilesScrollbackAndLive() {
        // 10-row pane on a 50-row viewport with 100 lines of scrollback -> rowsUp = 40
        val layout = paneVerticalLayout(rows = 10, scrollbackRows = 100, lineH = 10f, viewH = 500f, scrollPx = 0f)
        assertEquals(600f, layout.maxScroll, 0.01f)
        assertEquals(40, layout.rowsUp)
        assertEquals(0f, layout.top, 0.01f)
        assertEquals(
            listOf(
                RenderSlice(topRow = -40, offsetY = 0f, clipHeight = 100f),
                RenderSlice(topRow = -30, offsetY = 100f, clipHeight = 100f),
                RenderSlice(topRow = -20, offsetY = 200f, clipHeight = 100f),
                RenderSlice(topRow = -10, offsetY = 300f, clipHeight = 100f),
                RenderSlice(topRow = 0, offsetY = 400f, clipHeight = null),
            ),
            layout.slices,
        )
        assertTrue(layout.slices.all { it.topRow <= 0 })
    }

    @Test
    fun shortPaneWithNoScrollbackBottomAlignsAndHasZeroMaxScroll() {
        val layout = paneVerticalLayout(rows = 20, scrollbackRows = 0, lineH = 20f, viewH = 1000f, scrollPx = 200f)
        assertEquals(0f, layout.maxScroll, 0.01f)
        assertEquals(0f, layout.scrollPx, 0.01f)
        assertEquals(0, layout.rowsUp)
        assertEquals(600f, layout.top, 0.01f)
        assertEquals(listOf(RenderSlice(topRow = 0, offsetY = 0f, clipHeight = null)), layout.slices)
    }

    @Test
    fun maxScrollClampsToOldestScrollbackRowWithoutBlankGapAbove() {
        // 41-row pane + 10 scrollback = 51 rows total on a 50-row viewport
        val layout = paneVerticalLayout(rows = 41, scrollbackRows = 10, lineH = 20f, viewH = 1000f, scrollPx = 500f)
        assertEquals(20f, layout.maxScroll, 0.01f)
        assertEquals(20f, layout.scrollPx, 0.01f)
        assertEquals(10, layout.rowsUp)
        // Oldest scrollback row (-10) aligns cleanly to y = 0
        assertEquals(0f, layout.top, 0.01f)
    }

    @Test
    fun scrolledDeepIntoScrollbackSkipsOffScreenLivePass() {
        // 41-row pane + 200 scrollback on a 50-row viewport, scrolled up 100 rows
        val layout = paneVerticalLayout(rows = 41, scrollbackRows = 200, lineH = 20f, viewH = 1000f, scrollPx = 2000f)
        assertEquals(109, layout.rowsUp)
        assertEquals(0f, layout.top, 0.01f)
        assertEquals(
            listOf(
                RenderSlice(topRow = -109, offsetY = 0f, clipHeight = 41 * 20f),
                RenderSlice(topRow = -68, offsetY = 41 * 20f, clipHeight = 41 * 20f),
            ),
            layout.slices,
        )
        assertNull(layout.slices.firstOrNull { it.topRow == 0 })
    }
}
