package com.ultimate.launcher.ui.standby

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultimate.launcher.core.AppGraph
import com.ultimate.launcher.data.settings.ClockStyle
import com.ultimate.launcher.ui.common.rememberBattery
import com.ultimate.launcher.ui.common.rememberNow
import com.ultimate.launcher.ui.theme.LauncherThemeProvider
import com.ultimate.launcher.ui.theme.WallpaperImages
import com.ultimate.launcher.ui.theme.fontFamily
import com.ultimate.launcher.ui.widgets.AgendaPlain
import com.ultimate.launcher.ui.widgets.AnalogClock
import com.ultimate.launcher.ui.widgets.FlipClock
import com.ultimate.launcher.ui.widgets.MonthCalendar
import com.ultimate.launcher.ui.widgets.WidgetConfig
import com.ultimate.launcher.ui.widgets.rememberImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * StandBy / desk clock / lock-screen companion. Shown over the keyguard only while it is open
 * (showWhenLocked); it never dismisses or replaces the secure lock screen. Burn-in protection
 * shifts content every minute; night mode tints everything red.
 */
class StandByActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val g = AppGraph.get(this)
        setContent {
            val s by g.settings.settings.collectAsStateWithLifecycle()
            if (s.aodMode) window.attributes = window.attributes.apply { screenBrightness = 0.05f }
            LauncherThemeProvider(s, true, null, WallpaperImages(null, null, 1f, 1f)) {
                val now by rememberNow(1000)
                val battery by rememberBattery()
                val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
                val night = s.standbyNightMode && (hour >= 22 || hour < 6)
                val fg = if (night) Color(0xFFB00000) else Color(s.companionClockColor)
                val minute = now / 60_000
                val shiftX = (((minute % 5) - 2) * 3).toInt()
                val shiftY = ((((minute / 5) % 5) - 2) * 3).toInt()
                val bg = rememberImage(s.companionBackground, 1600)
                val depth = rememberImage(s.companionDepthForeground, 1600)
                val photos = s.standbyPhotos
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    if (bg != null && !s.aodMode && !night) Image(bg, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.8f)
                    val pages = if (s.aodMode) 1 else 3
                    val pager = rememberPagerState { pages }
                    HorizontalPager(pager, Modifier.fillMaxSize().offset(shiftX.dp, shiftY.dp)) { p ->
                        when (p) {
                            0 -> Box(Modifier.fillMaxSize()) {
                                BigClock(s.standbyClock, now, fg, fontFamily(s.companionClockFont, s.customFontPath), Modifier.align(Alignment.TopCenter).padding(top = (s.companionClockTop * 400).dp))
                                Text(SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(now)) + "  ·  ${battery.level}%" + if (battery.charging) " ⚡" else "", color = fg.copy(alpha = 0.7f), fontSize = 18.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(32.dp))
                                // Depth effect: a user-supplied transparent foreground drawn over the clock.
                                if (depth != null && !night && !s.aodMode) Image(depth, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            1 -> Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                Box(Modifier.weight(1f).fillMaxHeight()) { AnalogClock(WidgetConfig(showSeconds = true, textColor = fg.toArgb().toLong() and 0xFFFFFFFFL), Modifier.align(Alignment.Center)) }
                                Box(Modifier.weight(1f).fillMaxHeight()) { MonthCalendar(WidgetConfig(textColor = 0xFFFFFFFF), wide = true) }
                            }
                            else -> Box(Modifier.fillMaxSize()) {
                                if (photos.isEmpty()) Box(Modifier.fillMaxSize().padding(24.dp)) { AgendaPlain() }
                                else {
                                    val img = rememberImage(photos[((now / 15_000) % photos.size).toInt()], 1600)
                                    if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = if (night) ColorFilter.tint(Color(0x88B00000), androidx.compose.ui.graphics.BlendMode.Multiply) else null)
                                }
                            }
                        }
                    }
                    if (night) Box(Modifier.fillMaxSize().background(Color(0x22FF0000)))
                }
            }
        }
    }
}

@Composable
fun BigClock(style: ClockStyle, now: Long, color: Color, font: FontFamily, modifier: Modifier) {
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
    when (style) {
        ClockStyle.ANALOG -> Box(modifier.fillMaxWidth(0.5f)) { AnalogClock(WidgetConfig(showSeconds = true, textColor = color.toArgb().toLong() and 0xFFFFFFFFL)) }
        ClockStyle.FLIP -> Box(modifier.fillMaxWidth(0.8f).fillMaxHeight(0.45f)) { FlipClock(WidgetConfig()) }
        ClockStyle.BOLD -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(time.substring(0, 2), color = color, fontSize = 150.sp, fontWeight = FontWeight.Black, fontFamily = font, lineHeight = 140.sp)
            Text(time.substring(3), color = color.copy(alpha = 0.85f), fontSize = 150.sp, fontWeight = FontWeight.Black, fontFamily = font, lineHeight = 140.sp)
        }
        ClockStyle.DOT -> Text(time, modifier, color = color, fontSize = 120.sp, fontFamily = FontFamily.Monospace)
        ClockStyle.DIGITAL -> Text(time, modifier, color = color, fontSize = 130.sp, fontWeight = FontWeight.Thin, fontFamily = font)
    }
}
