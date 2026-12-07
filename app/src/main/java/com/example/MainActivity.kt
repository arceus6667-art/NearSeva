package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LocalizationManager
import com.example.ui.NearSevaApp
import com.example.ui.theme.NearSevaTheme
import com.example.ui.viewmodel.NearSevaViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    private val viewModel: NearSevaViewModel by viewModels {
        val app = application as NearSevaApplication
        NearSevaViewModel.Factory(
            repository = app.container.repository,
            localizationManager = app.container.localizationManager,
        )
    }

    override fun attachBaseContext(newBase: Context) {
        val langCode = runCatching {
            runBlocking { LocalizationManager(newBase).languageFlow.first().code }
        }.getOrDefault("en")
        super.attachBaseContext(LocalizationManager.wrapContext(newBase, langCode))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntentDeepLink(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val baseContext = LocalContext.current
            val localizedContext = remember(baseContext, state.language.code) {
                LocalizationManager.wrapContextForCompose(baseContext, state.language.code)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity,
            ) {
                NearSevaTheme(languageCode = state.language.code) {
                    NearSevaApp(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntentDeepLink(intent)
    }

    private fun handleIntentDeepLink(intent: Intent?) {
        val uriString = intent?.dataString ?: intent?.getStringExtra("deep_link")
        if (!uriString.isNullOrBlank()) {
            viewModel.handleDeepLink(uriString)
        }
    }
}
