package pl.syzygy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import pl.syzygy.ui.navigation.SyzygyNavHost
import pl.syzygy.ui.theme.SyzygyTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SyzygyTheme {
                SyzygyNavHost()
            }
        }
    }
}
