package com.samur005.rwxadmin

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.samur005.rwxadmin.ui.AppRoot
import com.samur005.rwxadmin.ui.theme.RwxTheme

class MainActivity : FragmentActivity() {
    private var locked by mutableStateOf(false)
    private var stoppedAt = 0L

    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val c = container
        if (BuildConfig.BUILD_TYPE != "release") intent?.getStringExtra("dbg_url")?.let { u ->
            // Debug-only test hook (not present in release logic): add a panel from adb intent extras.
            c.store.upsert(com.samur005.rwxadmin.data.Panel("dbg", "Debug", u, intent.getStringExtra("dbg_token") ?: ""))
        }
        locked = c.settings.lockEnabled.value && savedInstanceState?.getBoolean("unlocked") != true
        if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        val startRoute = intent?.getStringExtra(EXTRA_ROUTE)
        val crashReport = com.samur005.rwxadmin.util.CrashLog.takePending()
        setContent {
            val theme by c.settings.theme.collectAsState()
            var report by remember { mutableStateOf(crashReport) }
            RwxTheme(theme) {
                com.samur005.rwxadmin.ui.common.AppBackdrop {
                    if (locked) LockScreen { authenticate() } else AppRoot(startRoute)
                    report?.let { com.samur005.rwxadmin.ui.screens.CrashReportDialog(it) { report = null } }
                }
            }
        }
        if (locked) authenticate()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("unlocked", !locked)
    }

    override fun onStop() { super.onStop(); stoppedAt = SystemClock.elapsedRealtime() }

    override fun onStart() {
        super.onStart()
        if (container.settings.lockEnabled.value && stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > 60_000 && !locked) {
            locked = true
            authenticate()
        }
    }

    private fun authenticate() {
        val auth = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) {
            // No screen lock configured on the device: nothing to verify against.
            locked = false
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { locked = false }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.lock_title))
                .setSubtitle(getString(R.string.lock_subtitle))
                .setAllowedAuthenticators(auth)
                .build(),
        )
    }

    companion object { const val EXTRA_ROUTE = "route" }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            com.samur005.rwxadmin.ui.common.IconBadge(Icons.Default.Lock, size = 80.dp)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(24.dp))
            com.samur005.rwxadmin.ui.common.GradientButton(onClick = onUnlock) { Text(stringResource(R.string.unlock)) }
        }
    }
}
