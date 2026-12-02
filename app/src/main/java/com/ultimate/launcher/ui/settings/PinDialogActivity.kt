package com.ultimate.launcher.ui.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import com.ultimate.launcher.core.AppGraph
import com.ultimate.launcher.data.backup.Crypto

/** Launcher PIN entry used when no device biometrics / credential are available. */
class PinDialogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val s = AppGraph.get(this).settings.settings.value
        var attempts = 0
        setContent {
            MaterialTheme(darkColorScheme()) {
                PinPrompt(intent.getStringExtra("reason") ?: "Enter PIN", onDone = { pin ->
                    if (Crypto.verifyPin(pin, s.pinHash, s.pinSalt)) { setResult(RESULT_OK); finish() }
                    else if (++attempts >= 5) { setResult(RESULT_CANCELED); finish() }
                    else android.widget.Toast.makeText(this, "Wrong PIN", android.widget.Toast.LENGTH_SHORT).show()
                }, onCancel = { setResult(RESULT_CANCELED); finish() })
            }
        }
    }
}
