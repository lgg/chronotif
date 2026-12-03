// SPDX-License-Identifier: GPL-3.0-or-later

package app.chronotif.ui

import android.app.Application
import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import app.chronotif.Prefs
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PanelHeaderAlignmentTest {
    @Before fun setup() {
        val ctx = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("chronotif", Context.MODE_PRIVATE).edit().clear().commit()
        Prefs.init(ctx)
    }

    @Test fun headerAndNotificationContainerShareHorizontalInset() {
        val controller = Robolectric.buildActivity(PanelActivity::class.java).create()
        try {
            val root = controller.get().findViewById<ViewGroup>(android.R.id.content)
                .getChildAt(0) as FrameLayout
            val scroll = (0 until root.childCount).map { root.getChildAt(it) }
                .filterIsInstance<ScrollView>().single()
            val column = scroll.getChildAt(0) as LinearLayout
            val header = column.getChildAt(0) as LinearLayout
            val cards = column.getChildAt(1) as LinearLayout
            assertEquals(cards.paddingLeft, header.paddingLeft)
            assertEquals(cards.paddingRight, header.paddingRight)
            assertEquals(controller.get().dp(12), header.paddingLeft)
        } finally {
            controller.destroy()
        }
    }

    @Test fun clockSizeAndFormatsPersist() {
        val ctx = RuntimeEnvironment.getApplication()
        Prefs.headerClockSize = 112
        Prefs.headerClockFormat = Prefs.CLOCK_FORMAT_24
        Prefs.headerShortWeekday = true
        Prefs.headerShortMonth = false
        Prefs.init(ctx)
        assertEquals(112, Prefs.headerClockSize)
        assertEquals(Prefs.CLOCK_FORMAT_24, Prefs.headerClockFormat)
        assertEquals(true, Prefs.headerShortWeekday)
        assertEquals(false, Prefs.headerShortMonth)
        assertEquals("HH:mm" to "HH:mm", PanelHeader.timePatterns(Prefs.CLOCK_FORMAT_24))
        assertEquals("h:mm" to "h:mm", PanelHeader.timePatterns(Prefs.CLOCK_FORMAT_12))
        assertEquals("h:mm" to "H:mm", PanelHeader.timePatterns(Prefs.CLOCK_FORMAT_SYSTEM))
        Prefs.headerClockSize = 200
        assertEquals(112, Prefs.headerClockSize)
    }

    @Test fun legacyHeaderSettingsAreReadWithoutLosingExplicitNewValues() {
        val ctx = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("chronotif", Context.MODE_PRIVATE).edit()
            .putInt("header_clock_size_sp", 100)
            .putBoolean("header_full_weekday", false)
            .putBoolean("header_full_month", true)
            .putBoolean("header_use_system_time_format", false)
            .putBoolean("header_override_24_hour", false).commit()
        assertEquals(100, Prefs.headerClockSize)
        assertEquals(true, Prefs.headerShortWeekday)
        assertEquals(false, Prefs.headerShortMonth)
        assertEquals(Prefs.CLOCK_FORMAT_12, Prefs.headerClockFormat)
        Prefs.headerShortWeekday = false
        assertEquals(false, Prefs.headerShortWeekday)
    }

    @Test fun measuredInkAlignmentReservesRoomForBothChildren() {
        val ctx = RuntimeEnvironment.getApplication()
        for (size in listOf(32f, 76f, 112f)) {
            for (align in listOf(Prefs.DATE_ALIGN_TOP, Prefs.DATE_ALIGN_CENTER, Prefs.DATE_ALIGN_BOTTOM)) {
                val clock = android.widget.TextView(ctx).apply {
                    text = "05:41"; textSize = size; includeFontPadding = false
                    setTextColor(android.graphics.Color.BLACK)
                }
                val date = android.widget.TextView(ctx).apply {
                    text = "Wednesday, December 2"; textSize = 15f; includeFontPadding = false
                    setTextColor(android.graphics.Color.BLACK)
                }
                val row = ClockDateRow(ctx, clock, date, true, align)
                row.measure(android.view.View.MeasureSpec.makeMeasureSpec(2000, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED))
                row.layout(0, 0, row.measuredWidth, row.measuredHeight)
                assertEquals(true, row.beside)
                val c = row.referenceGlyphInk(clock, true)!!
                val d = row.referenceGlyphInk(date, false)!!
                val delta = when (align) {
                    Prefs.DATE_ALIGN_TOP -> clock.top + c.first - date.top - d.first
                    Prefs.DATE_ALIGN_BOTTOM -> clock.top + c.last - date.top - d.last
                    else -> (2 * clock.top + c.first + c.last) - (2 * date.top + d.first + d.last)
                }
                org.junit.Assert.assertTrue(kotlin.math.abs(delta) <= 1)
                org.junit.Assert.assertTrue(clock.top >= 0 && date.top >= 0 &&
                    clock.bottom <= row.height && date.bottom <= row.height)
            }
        }
    }

    // Legacy graphics reports synthetic text widths independent of font size.
    // Use real font metrics on API 34, supported by the Windows native runtime.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34])
    @Test fun oversizedClockFitsAndRestoresPreferredSize() {
        val ctx = RuntimeEnvironment.getApplication()
        val clock = android.widget.TextView(ctx).apply { text = "23:59"; textSize = 112f; maxLines = 1 }
        val date = android.widget.TextView(ctx).apply { text = "Wednesday, December 2"; textSize = 15f }
        val size = clock.textSize
        val narrowWidth = 100
        val fullTextWidth = clock.paint.measureText(clock.text.toString())
        org.junit.Assert.assertTrue("The preferred font must actually exceed the available width", fullTextWidth > narrowWidth)
        val row = ClockDateRow(ctx, clock, date, true, Prefs.DATE_ALIGN_BOTTOM)
        val unspecified = android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED)
        row.measure(android.view.View.MeasureSpec.makeMeasureSpec(narrowWidth, android.view.View.MeasureSpec.EXACTLY), unspecified)
        org.junit.Assert.assertTrue("Clock should shrink on a narrow screen", clock.textSize < size)
        org.junit.Assert.assertTrue(clock.measuredWidth <= narrowWidth)
        org.junit.Assert.assertTrue("All digits must fit at the reduced size",
            clock.paint.measureText(clock.text.toString()) <= narrowWidth + 0.5f)
        org.junit.Assert.assertFalse("Date should fall below the clock when space is exhausted", row.beside)
        row.measure(android.view.View.MeasureSpec.makeMeasureSpec(2000, android.view.View.MeasureSpec.EXACTLY), unspecified)
        assertEquals(size, clock.textSize, 0.1f)
        org.junit.Assert.assertTrue("Date should return beside the clock on a wide screen", row.beside)
        row.measure(android.view.View.MeasureSpec.makeMeasureSpec(narrowWidth, android.view.View.MeasureSpec.EXACTLY), unspecified)
        org.junit.Assert.assertTrue("Clock should shrink again after resizing", clock.textSize < size)
    }
}
