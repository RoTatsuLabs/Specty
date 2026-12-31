package com.rotatsulabs.specty

import com.rotatsulabs.specty.dev.AppLog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotatsulabs.specty.ui.AppLanguage
import com.rotatsulabs.specty.ui.MainViewModel
import com.rotatsulabs.specty.ui.SpectyApp
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.rotatsulabs.specty.ui.design.LocalThemeReveal
import com.rotatsulabs.specty.ui.design.ThemeRevealAccent
import com.rotatsulabs.specty.ui.design.ThemeRevealHost
import com.rotatsulabs.specty.ui.design.rememberThemeReveal
import com.rotatsulabs.specty.ui.theme.SpectyTheme
import com.rotatsulabs.specty.ui.theme.isDarkFor

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.analyze(uri)
    }

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.addFolder(uri)
    }

    private val excludePicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.excludeFolder(uri)
    }

    private val comparePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.startCompare(uri)
    }

    private val pairPicker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.size == 2) viewModel.compareTracks(uris[0], uris[1])
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLog.init(applicationContext)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()
            val rowStyle by viewModel.rowStyle.collectAsStateWithLifecycle()
            val haptics by viewModel.haptics.collectAsStateWithLifecycle()
            val feedback = LocalHapticFeedback.current
            val dark = isDarkFor(appearance)
            DisposableEffect(dark) {
                // Keep the system bar icons readable against the in-app theme, not just the system one.
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            val reveal = rememberThemeReveal()
            // Android 12 and older switch language in place: re-provide a context whose resources follow it.
            val revision = AppLanguage.revision
            val base = LocalContext.current
            val inPlace = Build.VERSION.SDK_INT < 33 && revision > 0
            val localized = remember(revision, base) { if (inPlace) AppLanguage.localized(base) else base }
            val config = if (inPlace) localized.resources.configuration else LocalConfiguration.current
            LaunchedEffect(config.locales.toLanguageTags(), revision) { AppLanguage.lift() }
            val fluidField = remember { com.rotatsulabs.specty.kit.FluidField() }
            val shown by animateFloatAsState(if (AppLanguage.veil) 0f else 1f, tween(200), label = "languageVeil")
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides config,
                LocalThemeReveal provides reveal,
                com.rotatsulabs.specty.ui.theme.LocalReducedMotion provides appearance.reduceMotion,
                com.rotatsulabs.specty.ui.LocalRowStyle provides rowStyle,
                com.rotatsulabs.specty.kit.LocalFluid provides (appearance.fluid && !appearance.reduceMotion),
                com.rotatsulabs.specty.kit.LocalFluidField provides fluidField,
                LocalHapticFeedback provides if (haptics) feedback else NoHaptics,
            ) {
                ThemeRevealHost(reveal) {
                    SpectyTheme(appearance) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown }) {
                                ThemeRevealAccent(reveal)
                                SpectyApp(
                                    viewModel = viewModel,
                                    onPickFile = { picker.launch(arrayOf("audio/*", "application/ogg")) },
                                    onPickFolder = { folderPicker.launch(null) },
                                    onPickExcluded = { excludePicker.launch(null) },
                                    onPickCompare = { comparePicker.launch(arrayOf("audio/*", "application/ogg")) },
                                    onPickPair = { pairPicker.launch(arrayOf("audio/*", "application/ogg")) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let(viewModel::analyze)
        }
    }
}

/** Stands in for the system's feedback while vibration is turned off. */
private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}
