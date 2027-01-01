package com.sattchittanand.yoga

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.sattchittanand.yoga.ui.App
import com.sattchittanand.yoga.ui.YogaTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    /** Loads the app in the language chosen inside it (English, Hindi or Marathi), whatever the phone's language. */
    override fun attachBaseContext(newBase: Context) {
        Locale.setDefault(Locale.forLanguageTag(Prefs.lang(newBase)))
        super.attachBaseContext(newBase.inAppLanguage())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        vm.openTab = intent.getStringExtra(TAB)
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) vm.openTab = intent.getStringExtra(TAB)
        setContent {
            YogaTheme {
                App(vm) { lang ->
                    vm.setLanguage(lang)
                    recreate()
                }
            }
        }
    }

    companion object {
        private const val TAB = "tab"

        /** Opens the app on a tab, by its key: as it stands if it is open, else from its start. */
        fun openOn(context: Context, tab: String): Intent = Intent(context, MainActivity::class.java).putExtra(TAB, tab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
