package com.ultimate.launcher.ui.onboarding

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultimate.launcher.ui.home.LauncherViewModel

/** Welcome → set as default launcher → optional permissions → done. */
@Composable
fun Onboarding(vm: LauncherViewModel) {
    var step by remember { mutableIntStateOf(0) }
    val finish: () -> Unit = { vm.updateSettings { it.copy(onboardingDone = true) } }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B1E4F), Color(0xFF3A1C71), Color(0xFFD76D77)))).windowInsetsPadding(WindowInsets.safeDrawing).padding(28.dp),
    ) {
        Column(Modifier.align(Alignment.Center).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (step) {
                0 -> {
                    Text("Welcome", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                    Text("A glass home screen with folders, widgets, App Library, Spotlight, Control Center and more.", color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                    Button({ step = 1 }) { Text("Continue") }
                }
                1 -> {
                    Text("Make it your home screen", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text("Choose this launcher as the default Home app. App shortcuts in long-press menus need this.", color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                    Button({ vm.host?.startIntent(Intent(Settings.ACTION_HOME_SETTINGS)) }) { Text("Set as default") }
                    OutlinedButton({ step = 2 }) { Text("Next", color = Color.White) }
                }
                2 -> {
                    Text("Optional access", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("Everything is optional and stays on this device. You can change these later in Settings › Permissions.", color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                    OutlinedButton({ vm.host?.startIntent(vm.g.notifications.accessSettingsIntent()) }) { Text("Notifications & media (badges, Notification Center)", color = Color.White) }
                    OutlinedButton({ vm.host?.requestPermissions(arrayOf(android.Manifest.permission.READ_CONTACTS, android.Manifest.permission.READ_CALENDAR)) {} }) { Text("Contacts & calendar (search, widgets)", color = Color.White) }
                    Spacer(Modifier.height(6.dp))
                    Button(finish) { Text("Start") }
                }
            }
        }
    }
}
