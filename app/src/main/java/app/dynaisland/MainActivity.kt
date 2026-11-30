package app.dynaisland

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import app.dynaisland.overlay.Coordinator
import app.dynaisland.ui.AppRoot
import app.dynaisland.ui.DynaTheme

class MainActivity : ComponentActivity() {
    companion object {
        /** Bumped on every resume so permission cards re-check after the user returns from system settings. */
        var resumeTick by mutableIntStateOf(0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { DynaTheme { AppRoot() } }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
        Coordinator.refresh(this)
    }
}
