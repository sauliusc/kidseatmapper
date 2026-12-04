package lt.vidurys.app

import android.Manifest
import android.app.Application
import android.content.Intent
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lt.vidurys.app.auto.TripDetection
import lt.vidurys.app.data.Source
import lt.vidurys.app.ui.AppViewModel
import lt.vidurys.app.ui.Screen
import lt.vidurys.app.ui.screens.LoginScreen
import lt.vidurys.app.ui.screens.MainScaffold
import lt.vidurys.app.ui.screens.OnboardingScreen
import lt.vidurys.app.ui.screens.WithMessages
import lt.vidurys.app.ui.theme.Lime
import lt.vidurys.app.ui.theme.Night
import lt.vidurys.app.ui.theme.ViduryTheme

class ViduryApp : Application()

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        TripDetection.enable(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleSeatIntent(intent)

        setContent {
            ViduryTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                // Važiavimo stebėjimas – tik jei šeimos nustatymuose įjungta (leidimų prašom tik tada)
                val tripNotifications = state.family?.tripNotifications
                LaunchedEffect(tripNotifications) {
                    when (tripNotifications) {
                        true -> askPermissions()
                        false -> TripDetection.disable(this@MainActivity)
                        null -> Unit // šeima dar neužkrauta
                    }
                }
                when (state.screen) {
                    Screen.Loading -> Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Lime)
                    }
                    Screen.Login -> WithMessages(state.toast, vm::consumeToast) {
                        LoginScreen(state.busy, vm::signIn, vm::signUp, vm::sendPasswordReset)
                    }
                    Screen.Onboarding -> WithMessages(state.toast, vm::consumeToast) {
                        OnboardingScreen(state.busy, vm::joinFamily, vm::createFamily, vm::signOut)
                    }
                    Screen.Home -> MainScaffold(state, vm)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleSeatIntent(intent)
    }

    /** NFC lipdukas ar deep link `vidurys://seat` → start/stop. */
    private fun handleSeatIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "vidurys" || data.host != "seat") return
        val source = if (intent.action == NfcAdapter.ACTION_NDEF_DISCOVERED) Source.NFC else Source.MANUAL
        lifecycleScope.launch {
            // palaukiam kol bus užkrauta šeima
            vm.state.first { it.family != null }
            vm.toggleFromTag(source)
        }
    }

    private fun askPermissions() {
        val wanted = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Manifest.permission.ACTIVITY_RECOGNITION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (wanted.isEmpty()) TripDetection.enable(this) else permissions.launch(wanted.toTypedArray())
    }
}
