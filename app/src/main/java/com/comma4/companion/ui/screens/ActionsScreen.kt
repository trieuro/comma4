package com.comma4.companion.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.filled.WifiTetheringOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.comma4.companion.hotspot.HotspotAccessibilityService
import com.comma4.companion.hotspot.HotspotManager
import com.comma4.companion.settings.AppPreferences
import com.comma4.companion.ssh.SshConnectionManager
import com.comma4.companion.ssh.SshState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionsScreen() {
    val context = LocalContext.current.applicationContext as Application
    val ssh = SshConnectionManager.init(context)
    val sshState by ssh.state.collectAsState()
    val hotspot = HotspotManager.init(context)
    val hotspotMessage by hotspot.message.collectAsState()
    val preferences = remember { AppPreferences(context) }
    val sshHost by preferences.sshHost.collectAsState(initial = "10.113.223.40")
    val sshPort by preferences.sshPort.collectAsState(initial = "22")
    val sshUsername by preferences.sshUsername.collectAsState(initial = "comma")
    val sshUseKey by preferences.sshUseKey.collectAsState(initial = true)
    val hotspotSsid by preferences.hotspotSsid.collectAsState(initial = "TRoyphone")
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var confirmAction by remember { mutableStateOf<ActionItem?>(null) }
    var connectingStatus by remember { mutableStateOf<String?>(null) }

    // Show hotspot messages as snackbar
    hotspotMessage?.let { msg ->
        scope.launch {
            snackbar.showSnackbar(msg)
            hotspot.clearMessage()
        }
    }

    fun runCommand(command: String, successMsg: String) {
        scope.launch {
            try {
                val result = ssh.executeCommand(command)
                snackbar.showSnackbar(successMsg + if (result.isNotBlank()) ": $result" else "")
            } catch (e: Exception) {
                snackbar.showSnackbar("Error: ${e.message}")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Quick Actions") })
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Connect Comma4 — SSH connect
            SectionHeader("Connect Comma4")

            // Status display during connection
            connectingStatus?.let { status ->
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            // Connect SSH — scans for comma4 on any network
            ActionButton(
                text = if (sshState == SshState.CONNECTED) "Connected" else "Connect Comma4",
                icon = Icons.Default.Link,
                enabled = connectingStatus == null && sshState != SshState.CONNECTED,
                onClick = {
                    scope.launch {
                        try {
                            val host = sshHost
                            val port = sshPort.toIntOrNull() ?: 22

                            // Try configured host first
                            connectingStatus = "Connecting to $host..."
                            var connected = false
                            try {
                                val sock = java.net.Socket()
                                sock.connect(java.net.InetSocketAddress(host, port), 3000)
                                sock.close()
                                connectingStatus = "Connecting SSH..."
                                ssh.connect(host = host, port = port, username = sshUsername, useKey = sshUseKey)
                                connected = ssh.isConnected
                            } catch (_: Exception) { }

                            // If not found, scan local network
                            if (!connected) {
                                connectingStatus = "Scanning local network for comma4..."
                                val wifiIps = mutableListOf<String>()
                                val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
                                while (interfaces.hasMoreElements()) {
                                    val iface = interfaces.nextElement()
                                    if (!iface.isUp) continue
                                    for (addr in iface.inetAddresses) {
                                        if (addr is java.net.Inet4Address && !addr.isLoopbackAddress) {
                                            val parts = addr.hostAddress!!.split(".")
                                            if (parts.size == 4) {
                                                val subnet = "${parts[0]}.${parts[1]}.${parts[2]}"
                                                for (i in 1..254) {
                                                    val ip = "$subnet.$i"
                                                    if (ip != addr.hostAddress) wifiIps.add(ip)
                                                }
                                            }
                                        }
                                    }
                                }

                                for (ip in wifiIps) {
                                    try {
                                        val sock = java.net.Socket()
                                        sock.connect(java.net.InetSocketAddress(ip, port), 200)
                                        sock.close()
                                        connectingStatus = "Found comma4 at $ip, connecting..."
                                        ssh.connect(host = ip, port = port, username = sshUsername, useKey = sshUseKey)
                                        if (ssh.isConnected) {
                                            connected = true
                                            break
                                        }
                                    } catch (_: Exception) { }
                                }
                            }

                            connectingStatus = null
                            if (connected) {
                                snackbar.showSnackbar("Connected to comma4!")
                            } else {
                                snackbar.showSnackbar("Comma4 not found — check that it's on the same network")
                            }
                        } catch (e: Exception) {
                            connectingStatus = null
                            snackbar.showSnackbar("Error: ${e.message}")
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Hotspot — optional, for when you need internet on comma4 (maps)
            SectionHeader("Hotspot (for Maps)")

            if (!HotspotAccessibilityService.isRunning()) {
                ActionButton(
                    text = "Setup Auto-Toggle (one-time)",
                    icon = Icons.Default.Accessibility,
                    enabled = true,
                    onClick = { hotspot.openAccessibilitySettings() }
                )
            }

            ActionButton(
                text = "Enable Hotspot",
                icon = Icons.Default.WifiTethering,
                enabled = true,
                onClick = { hotspot.enableHotspot() }
            )

            ActionButton(
                text = "Disable Hotspot",
                icon = Icons.Default.WifiTetheringOff,
                enabled = true,
                onClick = { hotspot.disableHotspot() }
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (sshState != SshState.CONNECTED) {
                Text(
                    text = "Connect via SSH first to use actions below",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            // sunnypilot controls
            SectionHeader("sunnypilot")

            ActionButton(
                text = "Restart sunnypilot",
                icon = Icons.Default.Refresh,
                enabled = sshState == SshState.CONNECTED,
                onClick = {
                    confirmAction = ActionItem(
                        "Restart sunnypilot",
                        "cd /data/openpilot && pkill -f manager.py; sleep 2; exec ./launch_openpilot.sh &",
                        "sunnypilot restarting"
                    )
                }
            )

            ActionButton(
                text = "Stop sunnypilot",
                icon = Icons.Default.Stop,
                enabled = sshState == SshState.CONNECTED,
                onClick = {
                    confirmAction = ActionItem(
                        "Stop sunnypilot",
                        "pkill -f manager.py",
                        "sunnypilot stopped"
                    )
                }
            )

            ActionButton(
                text = "Start sunnypilot",
                icon = Icons.Default.PlayArrow,
                enabled = sshState == SshState.CONNECTED,
                onClick = {
                    runCommand(
                        "cd /data/openpilot && nohup ./launch_openpilot.sh > /dev/null 2>&1 &",
                        "sunnypilot starting"
                    )
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Update
            SectionHeader("Software")

            ActionButton(
                text = "Check for updates",
                icon = Icons.Default.Update,
                enabled = sshState == SshState.CONNECTED,
                onClick = {
                    runCommand(
                        "cd /data/openpilot && git fetch origin && git log HEAD..origin/master --oneline | head -5 || echo 'Up to date'",
                        "Update check"
                    )
                }
            )

            ActionButton(
                text = "Pull latest & restart",
                icon = Icons.Default.Update,
                enabled = sshState == SshState.CONNECTED,
                onClick = {
                    confirmAction = ActionItem(
                        "Pull latest & restart",
                        "cd /data/openpilot && git pull && pkill -f manager.py; sleep 2; exec ./launch_openpilot.sh &",
                        "Pulling update and restarting"
                    )
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Storage
            SectionHeader("Storage")

            ActionButton(
                text = "Clear old drives (keep last 5)",
                icon = Icons.Default.Delete,
                enabled = sshState == SshState.CONNECTED,
                onClick = {
                    confirmAction = ActionItem(
                        "Clear old drives",
                        "cd /data/media/0/realdata && ls -dt 20* | tail -n +6 | xargs rm -rf 2>/dev/null; echo \"Kept newest 5 drives\"",
                        "Old drives cleared"
                    )
                }
            )

            ActionButton(
                text = "Clear crash logs",
                icon = Icons.Default.Delete,
                enabled = sshState == SshState.CONNECTED,
                onClick = {
                    runCommand(
                        "rm -rf /data/community/crashes/* 2>/dev/null && echo 'Cleared'",
                        "Crash logs cleared"
                    )
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Device
            SectionHeader("Device")

            ActionButton(
                text = "Reboot device",
                icon = Icons.Default.RestartAlt,
                enabled = sshState == SshState.CONNECTED,
                destructive = true,
                onClick = {
                    confirmAction = ActionItem(
                        "Reboot device",
                        "sudo reboot",
                        "Device rebooting"
                    )
                }
            )

            ActionButton(
                text = "Shut down device",
                icon = Icons.Default.PowerSettingsNew,
                enabled = sshState == SshState.CONNECTED,
                destructive = true,
                onClick = {
                    confirmAction = ActionItem(
                        "Shut down device",
                        "sudo poweroff",
                        "Device shutting down"
                    )
                }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // Confirmation dialog
    confirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text("Confirm: ${action.title}") },
            text = { Text("Are you sure you want to ${action.title.lowercase()}?") },
            confirmButton = {
                TextButton(onClick = {
                    runCommand(action.command, action.successMsg)
                    confirmAction = null
                }) {
                    Text("Yes")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private data class ActionItem(
    val title: String,
    val command: String,
    val successMsg: String
)

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

@Composable
private fun ActionButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    if (destructive) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
            Text(text)
        }
    } else {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
            Text(text)
        }
    }
}
