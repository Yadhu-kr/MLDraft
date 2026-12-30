package com.draftforge.mlcounter

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.draftforge.mlcounter.data.model.MatrixThemeMode
import com.draftforge.mlcounter.data.model.UserProfile
import com.draftforge.mlcounter.overlay.DraftOverlayService
import com.draftforge.mlcounter.ui.DraftForgeApp
import com.draftforge.mlcounter.ui.theme.DraftForgeTheme

class MainActivity : ComponentActivity() {

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            DraftOverlayService.start(this, result.resultCode, result.data!!)
            Toast.makeText(this, "DraftForge Live HUD started", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Screen capture permission cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val container = (application as DraftForgeApplication).container

        setContent {
            val profile by container.preferencesRepository.userProfile.collectAsState(initial = UserProfile())
            val isLight = profile.themeMode == MatrixThemeMode.PARCHMENT

            LaunchedEffect(isLight) {
                enableEdgeToEdge(
                    statusBarStyle = if (isLight) {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isLight) {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    }
                )
            }

            DraftForgeTheme(themeMode = profile.themeMode) {
                DraftForgeApp(
                    container = container,
                    profile = profile,
                    onRequestStartOverlay = { requestStartOverlay() }
                )
            }
        }
    }

    private fun requestStartOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Enable 'Display over other apps' first", Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }
}
