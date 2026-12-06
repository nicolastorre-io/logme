package com.nicolastorreio.logme

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolastorreio.logme.data.ThemeMode
import com.nicolastorreio.logme.ui.LogmeRoot
import com.nicolastorreio.logme.ui.theme.LogmeTheme

/** FragmentActivity because BiometricPrompt needs one. */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // No screenshots and a blank preview in recents; left off in debug builds to allow screenshots while developing.
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        selectNotebookOf(intent)
        val preferences = (application as LogmeApp).container.preferences
        setContent {
            val mode by preferences.themeMode.collectAsStateWithLifecycle()
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // The status and navigation bar icons follow the app's page, which may differ from the phone's mode.
            LaunchedEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            LogmeTheme(dark) {
                LogmeRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        selectNotebookOf(intent)
    }

    /** A reminder notification carries the id of its notebook: that notebook is shown after unlock. */
    private fun selectNotebookOf(intent: Intent?) {
        val notebookId = intent?.getLongExtra(EXTRA_NOTEBOOK_ID, NO_NOTEBOOK) ?: NO_NOTEBOOK
        if (notebookId != NO_NOTEBOOK) (application as LogmeApp).container.preferences.selectNotebook(notebookId)
    }

    companion object {
        const val EXTRA_NOTEBOOK_ID = "com.nicolastorreio.logme.extra.NOTEBOOK_ID"
        private const val NO_NOTEBOOK = -1L
    }
}
