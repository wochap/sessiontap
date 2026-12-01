package dev.sessiontap.android.ui.terminal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import com.termux.view.TerminalRenderer
import dev.sessiontap.android.net.InputState
import dev.sessiontap.android.net.TerminalCursor
import dev.sessiontap.android.net.TerminalFrame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PaneViewRenderTest {
    private fun snapshot(data: String, cols: Int, rows: Int, cursor: TerminalCursor) = TerminalFrame.Snapshot(
        seq = 0,
        cols = cols,
        rows = rows,
        cursor = cursor,
        data = Base64.getEncoder().encodeToString(data.toByteArray()),
        input = InputState(true),
    )

    private fun hasForegroundPixels(bitmap: Bitmap, yFrom: Int, yTo: Int): Boolean {
        for (y in yFrom.coerceAtLeast(0) until yTo.coerceAtMost(bitmap.height)) {
            for (x in 0 until bitmap.width) {
                if (bitmap.getPixel(x, y) != TerminalPalette.BACKGROUND) return true
            }
        }
        return false
    }

    @Test
    fun shortPaneWithScrollbackPaintsBottomLiveRows() {
        // 10-row split pane with 20 lines of scrollback (30 lines total)
        val lines = (1..30).joinToString("\r\n") { "ROW-%02d ############".format(it) }
        val pane = PaneEmulator().apply {
            reset(snapshot(lines, cols = 40, rows = 10, cursor = TerminalCursor(0, 9)))
        }
        val emu = pane.emulator!!
        val renderer = TerminalRenderer(20, Typeface.MONOSPACE)
        val lineH = renderer.fontLineSpacing.toFloat()
        // Viewport tall enough for 16 rows (6 rows taller than the 10-row pane)
        val viewH = (16 * lineH).toInt()
        val viewW = (40 * renderer.fontWidth).toInt().coerceAtLeast(200)
        val layout = paneVerticalLayout(
            rows = pane.rows,
            scrollbackRows = pane.scrollbackRows,
            lineH = lineH,
            viewH = viewH.toFloat(),
            scrollPx = 0f,
        )

        val bitmap = Bitmap.createBitmap(viewW, viewH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(TerminalPalette.BACKGROUND)
        canvas.save()
        canvas.translate(0f, layout.top)
        renderPaneSlices(canvas, renderer, emu, layout, viewW.toFloat())
        canvas.restore()

        // Top scrollback band (rows -6..-1) has painted glyphs
        assertTrue("expected scrollback text near top of viewport", hasForegroundPixels(bitmap, 0, (2 * lineH).toInt()))
        // Bottom live rows (rows 6..9, previously hidden behind the black box) have painted glyphs
        val bottomBandTop = (12 * lineH).toInt()
        assertTrue("expected live bottom rows to be painted, not black", hasForegroundPixels(bitmap, bottomBandTop, viewH))
        bitmap.recycle()
    }

    @Test
    fun lastLiveRowRendersUnclippedAboveBottomPadding() {
        val lines = (1..9).map { "LINE-%02d".format(it) } + listOf("gjpqy [auto] · [INSERT] · 95.0k")
        val pane = PaneEmulator().apply {
            reset(snapshot(lines.joinToString("\r\n"), cols = 40, rows = 10, cursor = TerminalCursor(0, 9)))
        }
        val emu = pane.emulator!!
        val renderer = TerminalRenderer(24, Typeface.MONOSPACE)
        val paint = android.graphics.Paint().apply {
            typeface = Typeface.MONOSPACE
            textSize = 24f
            isAntiAlias = true
        }
        val lineH = renderer.fontLineSpacing.toFloat()
        val ascentPad = rendererLineSpacingAndAscent(renderer, paint)
        val bottomPadPx = 20f
        val bottomInsetPx = ascentPad + bottomPadPx
        val viewH = (12 * lineH + bottomInsetPx).toInt()
        val viewW = (40 * renderer.fontWidth).toInt().coerceAtLeast(300)
        val layout = paneVerticalLayout(
            rows = pane.rows,
            scrollbackRows = pane.scrollbackRows,
            lineH = lineH,
            viewH = viewH.toFloat(),
            scrollPx = 0f,
            bottomInsetPx = bottomInsetPx,
        )

        val bitmap = Bitmap.createBitmap(viewW, viewH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(TerminalPalette.BACKGROUND)
        canvas.save()
        canvas.translate(0f, layout.top)
        renderPaneSlices(canvas, renderer, emu, layout, viewW.toFloat())
        canvas.restore()

        val padStart = (viewH - bottomPadPx).toInt()
        val lastRowTop = (padStart - lineH - ascentPad).toInt()
        assertTrue("expected last row glyphs above bottom padding", hasForegroundPixels(bitmap, lastRowTop, padStart))
        // Bottom padding strip stays clear so descenders are not clipped at viewH.
        org.junit.Assert.assertFalse("expected bottom padding strip to remain clear", hasForegroundPixels(bitmap, padStart + 2, viewH))
        bitmap.recycle()
    }
}
