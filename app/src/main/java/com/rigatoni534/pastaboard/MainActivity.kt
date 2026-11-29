package com.rigatoni534.pastaboard

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SettingsRepository
import com.rigatoni534.pastaboard.settings.SettingsScreen
import com.rigatoni534.pastaboard.setup.SetupScreen
import com.rigatoni534.pastaboard.setup.rememberImeStatus
import com.rigatoni534.pastaboard.ui.theme.PastaboardTheme
import kotlinx.coroutines.launch

/** First run: setup wizard. Afterwards: keyboard settings. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsFlow = SettingsRepository.flow(applicationContext)
        setContent {
            val settings: KeyboardSettings? by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
            val scope = rememberCoroutineScope()
            val current = settings ?: return@setContent

            fun change(transform: (KeyboardSettings) -> KeyboardSettings) {
                scope.launch { SettingsRepository.update(applicationContext, transform) }
            }

            PastaboardTheme(current) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    val motion = MaterialTheme.motionScheme
                    AnimatedContent(
                        targetState = current.onboarded,
                        transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
                        label = "screen",
                    ) { onboarded ->
                        if (!onboarded) {
                            SetupScreen(
                                status = rememberImeStatus(),
                                onOpenKeyboardSettings = { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                                onShowPicker = { getSystemService(InputMethodManager::class.java).showInputMethodPicker() },
                                onFinish = { change { it.copy(onboarded = true) } },
                            )
                        } else {
                            SettingsScreen(
                                settings = current,
                                onChange = ::change,
                                onRunSetup = { change { it.copy(onboarded = false) } },
                            )
                        }
                    }
                }
            }
        }
    }
}
