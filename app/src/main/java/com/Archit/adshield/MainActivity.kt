package com.Archit.adshield

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.Archit.adshield.ui.theme.AdshieldTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AdshieldTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainScreen()
                }
            }
        }
    }
}

@Composable
fun MainScreen() {
    val context = LocalContext.current

    // These three values come straight from the service and update the screen automatically
    val running by AdShieldVpnService.runningState.collectAsState()
    val blockedTotal by AdShieldVpnService.blockedTotal.collectAsState()
    val recent by AdShieldVpnService.recentBlocked.collectAsState()

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* we don't need to react to the answer */ }

    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startVpn(context)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        Text(text = "AdShield", fontSize = 32.sp)
        Text(
            text = if (running) "Protection is ON" else "Protection is OFF",
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))
        Text(text = "$blockedTotal", fontSize = 56.sp)
        Text(text = "requests blocked")

        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = {
            if (running) {
                stopVpn(context)
            } else {
                val permissionIntent = VpnService.prepare(context)
                if (permissionIntent != null) {
                    vpnLauncher.launch(permissionIntent)
                } else {
                    startVpn(context)
                }
            }
        }) {
            Text(if (running) "Stop" else "Start")
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Recently blocked",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.align(Alignment.Start)
        )
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(recent) { domain ->
                Text(text = domain, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}

private fun startVpn(context: Context) {
    ContextCompat.startForegroundService(
        context, Intent(context, AdShieldVpnService::class.java)
    )
}

private fun stopVpn(context: Context) {
    val intent = Intent(context, AdShieldVpnService::class.java)
        .setAction(AdShieldVpnService.ACTION_STOP)
    context.startService(intent)
}