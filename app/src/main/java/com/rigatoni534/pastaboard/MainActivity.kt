package com.rigatoni534.pastaboard

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rigatoni534.pastaboard.home.HomeScreen
import com.rigatoni534.pastaboard.more.MoreScreen
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SettingsRepository
import com.rigatoni534.pastaboard.settings.SettingsScreen
import com.rigatoni534.pastaboard.setup.SetupScreen
import com.rigatoni534.pastaboard.setup.rememberImeStatus
import com.rigatoni534.pastaboard.touch.TouchModel
import com.rigatoni534.pastaboard.trainer.TrainerScreen
import com.rigatoni534.pastaboard.ui.theme.PastaboardTheme
import kotlinx.coroutines.launch

private enum class Tab(val label: String, @param:DrawableRes val icon: Int, @param:DrawableRes val iconFilled: Int) {
    Home("Home", R.drawable.ms_home, R.drawable.ms_home_fill),
    Settings("Settings", R.drawable.ms_tune, R.drawable.ms_tune_fill),
    Train("Train", R.drawable.ms_model_training, R.drawable.ms_model_training_fill),
    More("More", R.drawable.ms_more_horiz, R.drawable.ms_more_horiz_fill),
}

/** First run: setup wizard. Afterwards: Home / Settings / Train / More. */
class MainActivity : ComponentActivity() {

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Toast.makeText(
            this,
            if (granted) "Microphone allowed. Tap the mic in the keyboard again." else "Voice typing needs the microphone",
            Toast.LENGTH_SHORT,
        ).show()
        if (granted) moveTaskToBack(true) // back to whatever you were typing in
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TouchModel.init(this)
        handleIntent(intent)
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
                        label = "onboarding",
                    ) { onboarded ->
                        if (!onboarded) {
                            SetupScreen(
                                status = rememberImeStatus(),
                                settings = current,
                                onChange = ::change,
                                onOpenKeyboardSettings = ::openKeyboardList,
                                onShowPicker = ::showKeyboardPicker,
                                onFinish = { change { it.copy(onboarded = true) } },
                            )
                        } else {
                            MainTabs(current, ::change)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** The keyboard opens us with [EXTRA_REQUEST_MIC] when voice typing needs permission. */
    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_REQUEST_MIC, false) == true) {
            intent.removeExtra(EXTRA_REQUEST_MIC)
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun openKeyboardList() = startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))

    private fun showKeyboardPicker() = getSystemService(InputMethodManager::class.java).showInputMethodPicker()

    @Composable
    private fun MainTabs(settings: KeyboardSettings, change: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
        var tab by rememberSaveable { mutableStateOf(Tab.Home) }
        val status = rememberImeStatus()
        Scaffold(
            bottomBar = {
                ShortNavigationBar {
                    Tab.entries.forEach { t ->
                        val selected = t == tab
                        ShortNavigationBarItem(
                            selected = selected,
                            onClick = { tab = t },
                            icon = { Icon(painterResource(if (selected) t.iconFilled else t.icon), contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { padding ->
            val motion = MaterialTheme.motionScheme
            Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
                    label = "tab",
                ) { t ->
                    when (t) {
                        Tab.Home -> HomeScreen(
                            settings = settings,
                            status = status,
                            onChange = change,
                            onSetup = { change { it.copy(onboarded = false) } },
                            onOpenTrainer = { tab = Tab.Train },
                        )
                        Tab.Settings -> SettingsScreen(
                            settings = settings,
                            onChange = change,
                            onOpenTrainer = { tab = Tab.Train },
                        )
                        Tab.Train -> TrainerScreen(keyPopup = settings.keyPopup)
                        Tab.More -> MoreScreen(onRunSetup = { change { it.copy(onboarded = false) } })
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_REQUEST_MIC = "com.rigatoni534.pastaboard.REQUEST_MIC"
    }
}
