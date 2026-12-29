package com.rigatoni534.pastaboard

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import com.rigatoni534.pastaboard.ui.PredictiveBackHost
import com.rigatoni534.pastaboard.ui.smartRoot
import com.rigatoni534.pastaboard.ui.smartTap
import android.Manifest
import android.content.Intent
import android.content.pm.ApplicationInfo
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
import com.rigatoni534.pastaboard.ui.glass.Surface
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import android.content.pm.PackageInstaller
import androidx.compose.runtime.LaunchedEffect
import com.rigatoni534.pastaboard.home.HomeScreen
import com.rigatoni534.pastaboard.update.UpdatePopup
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.rigatoni534.pastaboard.update.UpdateNotice
import com.rigatoni534.pastaboard.update.Updater
import com.rigatoni534.pastaboard.tour.TourScreen
import com.rigatoni534.pastaboard.ui.glass.AlertDialog
import com.rigatoni534.pastaboard.ui.glass.TextButton
import com.rigatoni534.pastaboard.update.WhatsNewDialog
import com.rigatoni534.pastaboard.update.releaseNoteFor
import com.rigatoni534.pastaboard.modules.ModuleStore
import com.rigatoni534.pastaboard.modules.ModulesScreen
import com.rigatoni534.pastaboard.more.MoreScreen
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SettingsRepository
import com.rigatoni534.pastaboard.settings.SettingsScreen
import com.rigatoni534.pastaboard.setup.SetupScreen
import com.rigatoni534.pastaboard.setup.rememberImeStatus
import com.rigatoni534.pastaboard.touch.TouchModel
import com.rigatoni534.pastaboard.trainer.TrainerScreen
import com.rigatoni534.pastaboard.ui.theme.PastaboardTheme
import com.rigatoni534.pastaboard.extras.snowCarve
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import com.kyant.backdrop.backdrops.layerBackdrop
import com.rigatoni534.pastaboard.ui.glassWallpaper
import kotlinx.coroutines.launch

private enum class Tab(val label: String, @param:DrawableRes val icon: Int, @param:DrawableRes val iconFilled: Int) {
    Home("Home", R.drawable.ms_home, R.drawable.ms_home_fill),
    Settings("Settings", R.drawable.ms_tune, R.drawable.ms_tune_fill),
    Modules("Modules", R.drawable.ms_extension, R.drawable.ms_extension_fill),
    Train("Train", R.drawable.ms_model_training, R.drawable.ms_model_training_fill),
    More("More", R.drawable.ms_more_horiz, R.drawable.ms_more_horiz_fill),
}

/** First run: setup wizard. Afterwards: Home / Settings / Train / More. */
class MainActivity : ComponentActivity() {
    /** A page another app asked us to open (Better Together → its settings), shown over the tabs. */
    private var requestedPage by mutableStateOf<String?>(null)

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
        ModuleStore.init(this)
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
              // Better Together (Experimental): the app wears the playing song's colors too.
              com.rigatoni534.pastaboard.integrations.SongTheme(current.songColors) {
              com.rigatoni534.pastaboard.ui.LiquidGlassRoot(current.liquidGlass && current.glassApp) {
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
                                onFinish = {
                                    offerTour = true
                                    change { it.copy(onboarded = true) }
                                },
                            )
                        } else if (com.rigatoni534.pastaboard.setup.SetupLarp.active) {
                            // Larp: every setup screen, on a throwaway copy of the settings.
                            var pretend by remember { mutableStateOf(current) }
                            SetupScreen(
                                status = com.rigatoni534.pastaboard.setup.ImeStatus(enabled = false, selected = false),
                                settings = pretend,
                                onChange = { t -> pretend = t(pretend) },
                                onOpenKeyboardSettings = {},
                                onShowPicker = {},
                                onFinish = { com.rigatoni534.pastaboard.setup.SetupLarp.active = false },
                                larp = true,
                            )
                        } else {
                            MainTabs(current, ::change)
                            WhatsNewOnUpdate()
                        }
                    }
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

    /** Shows the release notes once, the first time the app opens after an update. */
    @Composable
    private fun WhatsNewOnUpdate() {
        val prefs = remember { getSharedPreferences("app", MODE_PRIVATE) }
        val current = AppChannel.displayVersion
        var note by remember {
            mutableStateOf(
                if (prefs.getString("last_seen_version", null) != current) releaseNoteFor(current) else null,
            )
        }
        LaunchedEffect(Unit) { if (note == null) prefs.edit().putString("last_seen_version", current).apply() }
        note?.let {
            WhatsNewDialog(it) {
                prefs.edit().putString("last_seen_version", current).apply()
                note = null
            }
        }
    }

    /** Package installer callbacks (updates) and the keyboard's microphone permission request. */
    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Updater.ActionInstallStatus) {
            when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let(::launchInstallerConfirmation)
                }
                PackageInstaller.STATUS_SUCCESS -> Unit
                else -> Toast.makeText(
                    this,
                    intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "The update didn't install",
                    Toast.LENGTH_LONG,
                ).show()
            }
            return
        }
        if (intent?.action == ActionOpenStats) {
            // The Stats widget was tapped.
            requestedPage = "stats"
            return
        }
        if (intent?.action == com.rigatoni534.pastaboard.integrations.CoolIntegrations.ActionManage) {
            // Only ever opens the page where you allow or block apps; nothing changes by itself.
            requestedPage = "experimental"
            return
        }
        if (intent?.getBooleanExtra(EXTRA_REQUEST_MIC, false) == true) {
            intent.removeExtra(EXTRA_REQUEST_MIC)
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    /**
     * Any app can start this activity, so only open the confirmation screen if it really belongs
     * to the system's package installer, and never pass on access to files or links.
     */
    private fun launchInstallerConfirmation(confirm: Intent) {
        val target = packageManager.resolveActivity(confirm, 0)?.activityInfo ?: return
        val system = target.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
        if (!system || target.packageName == packageName) return
        confirm.removeFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
        )
        confirm.setClassName(target.packageName, target.name)
        runCatching { startActivity(confirm) }
    }

    private fun openKeyboardList() = startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))

    private fun showKeyboardPicker() = getSystemService(InputMethodManager::class.java).showInputMethodPicker()

    @Composable
    private fun MainTabs(settings: KeyboardSettings, change: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
        var tab by rememberSaveable { mutableStateOf(Tab.Home) }
        var showTour by rememberSaveable { mutableStateOf(false) }
        // Full-screen pages over the tabs: "stats", "extras" or "wrapped:<year>".
        var page by rememberSaveable { mutableStateOf<String?>(null) }
        LaunchedEffect(requestedPage) {
            requestedPage?.let { page = it; requestedPage = null }
        }
        val status = rememberImeStatus()
        // Every time the app opens (or comes back to the front), look for a newer release.
        LifecycleEventEffect(Lifecycle.Event.ON_START) { UpdateNotice.onAppOpened(this@MainActivity, AppChannel.displayVersion) }

        if (showTour) {
            com.rigatoni534.pastaboard.ui.PredictiveBackPage(onBack = { showTour = false }) {
                TourScreen(onDone = { showTour = false })
            }
            return
        }
        if (offerTour) {
            AlertDialog(
                onDismissRequest = { offerTour = false },
                icon = { Icon(painterResource(R.drawable.ms_keyboard), null) },
                title = { Text("Take a quick tour?") },
                text = { Text("Pastaboard has a few tricks other keyboards don't, like swiping the space bar and the toolbar. It takes about a minute.") },
                confirmButton = {
                    TextButton(onClick = {
                        offerTour = false
                        showTour = true
                    }) { Text("Show me") }
                },
                dismissButton = { TextButton(onClick = { offerTour = false }) { Text("Maybe later") } },
            )
        }
        // The floating glass tab bar bends the page under it, so the page is recorded for it.
        val glassPage = com.rigatoni534.pastaboard.ui.LocalLiquidGlass.current?.takeIf { settings.glassTabBar }?.let { com.kyant.backdrop.backdrops.rememberLayerBackdrop() }
        Box(Modifier.fillMaxSize().smartRoot()) {
        Scaffold(
            bottomBar = {
              if (glassPage != null) {
                // Liquid glass: a floating capsule over the page, like iOS 26.
                com.rigatoni534.pastaboard.ui.GlassTabBar(
                    glassPage, Tab.entries.size, tab.ordinal,
                    onSelect = { i ->
                        com.rigatoni534.pastaboard.ui.SmartMotion.open()
                        tab = Tab.entries[i]
                    },
                ) { i, selected ->
                    val t = Tab.entries[i]
                    val pop = remember { Animatable(1f) }
                    LaunchedEffect(selected) {
                        if (selected) {
                            pop.snapTo(0.78f)
                            pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
                        }
                    }
                    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    androidx.compose.foundation.layout.Column(
                        Modifier
                            .fillMaxSize()
                            .smartTap(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable(interactionSource = null, indication = null) {
                                if (t != tab) com.rigatoni534.pastaboard.ui.SmartMotion.open()
                                tab = t
                            },
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        val iconPainter = painterResource(if (selected) t.iconFilled else t.icon)
                        Icon(
                            iconPainter,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(24.dp).snowCarve(iconPainter).graphicsLayer {
                                scaleX = pop.value
                                scaleY = pop.value
                            },
                        )
                        Text(t.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                    }
                }
              } else {
                    ShortNavigationBar {
                        Tab.entries.forEach { t ->
                            val selected = t == tab
                            // The picked tab's icon pops: a quick squash and a springy bounce back.
                            val pop = remember { Animatable(1f) }
                            val navMotion = MaterialTheme.motionScheme
                            LaunchedEffect(selected) {
                                if (selected) {
                                    pop.snapTo(0.78f)
                                    pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
                                }
                            }
                            ShortNavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (t != tab) com.rigatoni534.pastaboard.ui.SmartMotion.open()
                                    tab = t
                                },
                                modifier = Modifier.smartTap(MaterialTheme.colorScheme.secondaryContainer),
                                icon = {
                                    val iconPainter = painterResource(if (selected) t.iconFilled else t.icon)
                                    Icon(
                                        iconPainter,
                                        contentDescription = null,
                                        modifier = Modifier.snowCarve(iconPainter).graphicsLayer {
                                            scaleX = pop.value
                                            scaleY = pop.value
                                        },
                                    )
                                },
                                label = { Text(t.label) },
                            )
                        }
                    }
              }
            },
        ) { padding ->
            val motion = MaterialTheme.motionScheme
            // Predictive back: on any tab but Home, swiping back shows Home underneath.
            PredictiveBackHost(
                current = tab,
                backTarget = Tab.Home,
                enabled = tab != Tab.Home,
                onBack = { tab = Tab.Home },
                modifier = if (glassPage != null) {
                    // The page runs under the glass bar (which bends it); lists leave room at the end.
                    Modifier.fillMaxSize().layerBackdrop(glassPage).background(com.rigatoni534.pastaboard.ui.LocalGlassBase.current).glassWallpaper()
                } else {
                    Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())
                },
                label = "tab",
                // Fade through: the new tab rises in slightly smaller and grows to size, nudged
                // toward the side it came from.
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    with(com.rigatoni534.pastaboard.ui.SmartMotion) { smartTransform(true) } ?: (fadeIn(motion.defaultEffectsSpec()) +
                        scaleIn(motion.defaultSpatialSpec(), initialScale = 0.94f) +
                        slideInHorizontally(motion.defaultSpatialSpec()) { w -> if (forward) w / 14 else -w / 14 })
                        .togetherWith(
                            fadeOut(motion.fastEffectsSpec()) +
                                scaleOut(motion.fastSpatialSpec(), targetScale = 0.97f),
                        )
                },
            ) { t ->
                  CompositionLocalProvider(
                      com.rigatoni534.pastaboard.ui.LocalBottomBarSpace provides if (glassPage != null) padding.calculateBottomPadding() else 0.dp,
                      com.rigatoni534.pastaboard.ui.LocalTabsCovered provides (page != null),
                  ) {
                    when (t) {
                        Tab.Home -> com.rigatoni534.pastaboard.ui.PlainInGlass(!settings.glassHome, floor = true) { HomeScreen(
                            settings = settings,
                            status = status,
                            onChange = change,
                            onSetup = { change { it.copy(onboarded = false) } },
                            onOpenTrainer = { com.rigatoni534.pastaboard.ui.SmartMotion.open(); tab = Tab.Train },
                            onOpenModules = { com.rigatoni534.pastaboard.ui.SmartMotion.open(); tab = Tab.Modules },
                            onOpenStats = { com.rigatoni534.pastaboard.ui.SmartMotion.open(); page = "stats" },
                            onOpenWrapped = { com.rigatoni534.pastaboard.ui.SmartMotion.open(); page = "wrapped:" + java.time.LocalDate.now().year },
                        ) }
                        else -> com.rigatoni534.pastaboard.ui.PlainInGlass(!settings.glassPages, floor = true) { when (t) {
                        Tab.Settings -> SettingsScreen(
                            settings = settings,
                            onChange = change,
                            onOpenTrainer = { tab = Tab.Train },
                        )
                        Tab.Train -> TrainerScreen()
                        Tab.Modules -> ModulesScreen()
                        Tab.More -> MoreScreen(
                            settings = settings,
                            onChange = change,
                            onRunSetup = { change { it.copy(onboarded = false) } },
                            onOpenTour = { showTour = true },
                            onOpenExtras = { com.rigatoni534.pastaboard.ui.SmartMotion.open(); page = "extras" },
                            onOpenWarmUp = { com.rigatoni534.pastaboard.ui.SmartMotion.open(); page = "warmup" },
                            onOpenExperimental = { com.rigatoni534.pastaboard.ui.SmartMotion.open(); page = "experimental" },
                            onOpenDeveloper = { com.rigatoni534.pastaboard.ui.SmartMotion.open(); page = "developer" },
                        )
                        else -> Unit
                        } }
                    }
                  }
            }
        }
        val pageMotion = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                with(com.rigatoni534.pastaboard.ui.SmartMotion) { smartTransform(targetState != null) } ?: (fadeIn(pageMotion.defaultEffectsSpec()) + scaleIn(pageMotion.defaultSpatialSpec(), initialScale = 0.94f))
                    .togetherWith(fadeOut(pageMotion.fastEffectsSpec()) + scaleOut(pageMotion.fastSpatialSpec(), targetScale = 0.97f))
            },
            label = "page",
        ) { p ->
            com.rigatoni534.pastaboard.ui.PlainInGlass(!settings.glassPages) {
            when {
                p == null -> Unit
                p == "experimental" -> com.rigatoni534.pastaboard.ui.PredictiveBackPage(onBack = { page = null }) {
                    com.rigatoni534.pastaboard.extras.ExperimentalScreen(settings, change, onBack = { page = null })
                }
                p == "warmup" -> com.rigatoni534.pastaboard.ui.PredictiveBackPage(onBack = { page = null }) {
                    com.rigatoni534.pastaboard.extras.WarmUpScreen(settings, change, onBack = { page = null })
                }
                p == "developer" -> com.rigatoni534.pastaboard.ui.PredictiveBackPage(onBack = { page = null }) {
                    com.rigatoni534.pastaboard.extras.DeveloperScreen(
                        onRedoSetup = {
                            page = null
                            change { it.copy(onboarded = false) }
                        },
                        onLarpSetup = { com.rigatoni534.pastaboard.setup.SetupLarp.active = true },
                        onBack = { page = null },
                    )
                }
                // Each page follows the predictive back gesture, with the tabs showing underneath.
                p == "stats" -> com.rigatoni534.pastaboard.ui.PredictiveBackPage(onBack = { page = null }) {
                    com.rigatoni534.pastaboard.stats.StatsScreen(onBack = { page = null }, onOpenWrapped = { y -> page = "wrapped:$y" })
                }
                p == "extras" -> com.rigatoni534.pastaboard.ui.PredictiveBackPage(onBack = { page = null }) {
                    com.rigatoni534.pastaboard.extras.ExtrasScreen(settings, change, onBack = { page = null })
                }
                p.startsWith("wrapped:") -> com.rigatoni534.pastaboard.ui.PredictiveBackPage(onBack = { page = null }) {
                    com.rigatoni534.pastaboard.stats.WrappedScreen(
                        year = p.substringAfter(':').toIntOrNull() ?: java.time.LocalDate.now().year,
                        onClose = { page = null },
                    )
                }
            }
            }
        }
        WrappedOffer(settings.statsEnabled) { page = "wrapped:" + java.time.LocalDate.now().year }
        if (settings.snowfall && com.rigatoni534.pastaboard.extras.snowSeason()) {
            com.rigatoni534.pastaboard.extras.SnowfallOverlay(
                pileUp = settings.snowPile,
                speed = settings.snowSpeed,
                rate = settings.snowRate,
                keep = settings.snowKeep,
                stick = settings.snowStick,
            )
        }
        if (settings.fireworks && com.rigatoni534.pastaboard.extras.newYearSeason()) {
            com.rigatoni534.pastaboard.extras.FireworksOverlay(rate = settings.fireworksRate)
        }
        com.rigatoni534.pastaboard.ui.SmartBurstOverlay()
        UpdatePopup()
        }
    }

    /** On Christmas (or the first time the app opens after it), offer this year's Wrapped once. */
    @Composable
    private fun WrappedOffer(statsOn: Boolean, onOpen: () -> Unit) {
        val prefs = remember { getSharedPreferences("app", MODE_PRIVATE) }
        val year = java.time.LocalDate.now().year
        var show by remember {
            mutableStateOf(statsOn && com.rigatoni534.pastaboard.stats.wrappedOpen() && prefs.getInt("wrapped_offered", 0) != year)
        }
        if (!show) return
        fun done() {
            prefs.edit().putInt("wrapped_offered", year).apply()
            show = false
        }
        AlertDialog(
            onDismissRequest = ::done,
            icon = { Icon(painterResource(R.drawable.ms_redeem), null) },
            title = { Text("Merry Christmas! 🎄") },
            text = { Text("Your Pastaboard Wrapped $year is ready: your whole year of typing, with a few fun facts.") },
            confirmButton = {
                TextButton(onClick = {
                    done()
                    onOpen()
                }) { Text("Unwrap it") }
            },
            dismissButton = { TextButton(onClick = ::done) { Text("Later") } },
        )
    }

    /** Set when setup finishes, so the tour is offered once. */
    private var offerTour by mutableStateOf(false)

    companion object {
        const val EXTRA_REQUEST_MIC = "com.rigatoni534.pastaboard.REQUEST_MIC"
        const val ActionOpenStats = "com.rigatoni534.pastaboard.OPEN_STATS"
    }
}
