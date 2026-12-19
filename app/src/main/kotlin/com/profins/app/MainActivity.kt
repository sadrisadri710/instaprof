package com.profins.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.profins.app.ui.ProfinsApp
import com.profins.core.designsystem.theme.ProfinsTheme
import com.profins.core.domain.model.ThemeMode
import com.profins.core.download.MagnetNotifier
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var pendingImport: List<Uri> = emptyList()

    /** Yalnızca Android 8-9: galeriye yazma izni. */
    private val storagePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.importShared(pendingImport)
        } else {
            Toast.makeText(this, R.string.import_permission_needed, Toast.LENGTH_LONG).show()
        }
        pendingImport = emptyList()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.uiState.value is MainUiState.Loading }
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        observeImports()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val ready = state as? MainUiState.Ready ?: return@setContent
            val dark = when (ready.preferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            ProfinsTheme(darkTheme = dark, dynamicColor = ready.preferences.dynamicColor) {
                ProfinsApp(state = ready, viewModel = viewModel, appVersion = BuildConfig.VERSION_NAME)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        viewModel.handleIntentData(intent?.data)
        viewModel.openProfileFromNotification(intent?.getStringExtra(MagnetNotifier.EXTRA_OPEN_PROFILE))
        intent?.removeExtra(MagnetNotifier.EXTRA_OPEN_PROFILE)
        val shared = SharedMediaIntent.uris(intent, ownPackage = packageName)
        if (shared.isEmpty()) return
        val needsLegacyPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (needsLegacyPermission) {
            pendingImport = shared
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            viewModel.importShared(shared)
        }
    }

    private fun observeImports() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.importEvents.collect { result ->
                    val message = when {
                        result == null -> getString(R.string.import_failed)
                        result.imported > 0 -> getString(R.string.import_done, result.imported)
                        else -> getString(R.string.import_nothing_new)
                    }
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
