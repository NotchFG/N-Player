package com.notch.nplayer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.notch.nplayer.data.repository.SongRepository
import com.notch.nplayer.ui.NPlayerRoot
import com.notch.nplayer.ui.theme.NPlayerTheme
import com.notch.nplayer.ui.viewmodel.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var songRepository: SongRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val permissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            // Con permiso de audio (o sin él) intentamos escanear igualmente
            startLibraryScan()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestMediaPermissions()
        setContent {
            val settings: SettingsViewModel = hiltViewModel()
            val themeMode by settings.themeMode.collectAsState()
            val backgroundImage by settings.backgroundImage.collectAsState()
            val backgroundScrim by settings.backgroundScrim.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }
            NPlayerTheme(darkTheme = darkTheme) {
                NPlayerRoot(
                    darkTheme = darkTheme,
                    backgroundImage = backgroundImage,
                    backgroundScrim = backgroundScrim,
                )
            }
        }
    }

    private fun requestMediaPermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) {
            if (!hasPermission(Manifest.permission.READ_MEDIA_AUDIO)) {
                needed.add(Manifest.permission.READ_MEDIA_AUDIO)
            }
            if (!hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            if (!hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)) {
                needed.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (Build.VERSION.SDK_INT <= 29 &&
                !hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            ) {
                needed.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        if (needed.isEmpty()) startLibraryScan() else permissionsLauncher.launch(needed.toTypedArray())
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun startLibraryScan() {
        scope.launch(Dispatchers.IO) {
            songRepository.refresh()
        }
    }
}
