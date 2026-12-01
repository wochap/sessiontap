package dev.sessiontap.android.ui.terminal

import dev.sessiontap.android.net.ScrollDirection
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

    @Test
    fun bottomInsetReservesSpaceBelowLastLiveRow() {
        // 40-row pane on a 1000px viewport with 40px bottom inset -> contentBottom = 960px
        val layout = paneVerticalLayout(
            rows = 40,
            scrollbackRows = 0,
            lineH = 20f,
            viewH = 1000f,
            scrollPx = 0f,
            bottomInsetPx = 40f,
        )
        assertEquals(0f, layout.maxScroll, 0.01f)
        // Live rows end at 960px (top = 960 - 800 = 160)
        assertEquals(160f, layout.top, 0.01f)

        // Tall 60-row pane (1200px) with 40px bottom inset -> maxScroll = 1200 - 960 = 240px
        val tall = paneVerticalLayout(
            rows = 60,
            scrollbackRows = 0,
            lineH = 20f,
            viewH = 1000f,
            scrollPx = 0f,
            bottomInsetPx = 40f,
        )
        assertEquals(240f, tall.maxScroll, 0.01f)
        assertEquals(-240f, tall.top, 0.01f)
    }

    @Test
    fun twoFingerParallelVerticalDragLocksToScrollAndEmitsWheelSteps() {
        val tracker = TwoFingerTracker(touchSlop = 12f, stepPx = 20f)
        // Below touch slop: undecided
        assertNull(tracker.onMove(prevDist = 200f, currDist = 201f, dy0 = 8f, dy1 = 8f))
        assertEquals(TwoFingerMode.Undecided, tracker.mode)
        // Drag down past slop -> natural scroll UP (1 step at 24px / 20px)
        assertEquals(
            TwoFingerAction.Scroll(ScrollDirection.Up, 1),
            tracker.onMove(prevDist = 201f, currDist = 202f, dy0 = 16f, dy1 = 16f),
        )
        assertEquals(TwoFingerMode.Scroll, tracker.mode)
        // Drag up 44px (residue was +4px -> -40px -> 2 steps Down)
        assertEquals(
            TwoFingerAction.Scroll(ScrollDirection.Down, 2),
            tracker.onMove(prevDist = 202f, currDist = 202f, dy0 = -44f, dy1 = -44f),
        )
    }

    @Test
    fun twoFingerAsymmetricVerticalDragStillLocksToScrollNotPinch() {
        val tracker = TwoFingerTracker(touchSlop = 12f, stepPx = 20f)
        // One finger leads (+28px) while the other lags (+12px), changing finger distance by 16px
        assertEquals(
            TwoFingerAction.Scroll(ScrollDirection.Up, 1),
            tracker.onMove(prevDist = 150f, currDist = 166f, dy0 = 28f, dy1 = 12f),
        )
        assertEquals(TwoFingerMode.Scroll, tracker.mode)
    }

    @Test
    fun twoFingerPinchLocksToZoomAndNeverEmitsScroll() {
        val tracker = TwoFingerTracker(touchSlop = 12f, stepPx = 20f)
        val action = tracker.onMove(prevDist = 200f, currDist = 240f, dy0 = -15f, dy1 = 15f)
        assertEquals(TwoFingerMode.Pinch, tracker.mode)
        assertTrue(action is TwoFingerAction.Zoom)
        assertEquals(1.2f, (action as TwoFingerAction.Zoom).factor, 0.001f)
        // Subsequent vertical jitter stays in Pinch mode
        val next = tracker.onMove(prevDist = 240f, currDist = 264f, dy0 = 50f, dy1 = 50f)
        assertEquals(TwoFingerMode.Pinch, tracker.mode)
        assertTrue(next is TwoFingerAction.Zoom)
    }
}
