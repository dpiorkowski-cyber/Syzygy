package pl.syzygy

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import dagger.hilt.android.AndroidEntryPoint
import pl.syzygy.ui.navigation.DeepLink
import pl.syzygy.ui.navigation.SyzygyNavHost
import pl.syzygy.ui.theme.SyzygyTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** A tapped notification waiting to be opened. */
    private val deepLink = mutableStateOf<DeepLink?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After recreation (e.g. rotation) the link was already opened.
        if (savedInstanceState == null) deepLink.value = DeepLink.from(intent)
        enableEdgeToEdge()
        setContent {
            SyzygyTheme {
                SyzygyNavHost(deepLink = deepLink.value, onDeepLinkOpened = { deepLink.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink.value = DeepLink.from(intent)
    }
}
