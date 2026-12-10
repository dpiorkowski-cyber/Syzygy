package pl.syzygy

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The app is Polish only. Android picks plural forms ("1 odcinek", "2 odcinki", "5 odcinków") by the
 * resources' locale, so on a phone set to another language Polish texts would get wrong forms.
 * We always run the app's resources in Polish.
 */
object AppLocale {
    val POLISH: Locale = Locale.forLanguageTag("pl-PL")

    fun wrap(base: Context): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(POLISH)
        return base.createConfigurationContext(config)
    }
}
