package com.comma4.companion.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.comma4.companion.settings.AppPreferences
import com.comma4.companion.ssh.SshConnectionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val preferences = remember { AppPreferences(context) }
    val ssh = SshConnectionManager.init(context.applicationContext)

    val sshHostPref by preferences.sshHost.collectAsState(initial = "192.168.43.1")
    val sshPortPref by preferences.sshPort.collectAsState(initial = "8022")
    val sshUsernamePref by preferences.sshUsername.collectAsState(initial = "comma")
    val sshPasswordPref by preferences.sshPassword.collectAsState(initial = "")
    val sshUseKey by preferences.sshUseKey.collectAsState(initial = true)
    val hotspotSsidPref by preferences.hotspotSsid.collectAsState(initial = "TRoyphone")

    // Local state for text fields, initialized from preferences
    var sshHost by remember(sshHostPref) { mutableStateOf(sshHostPref) }
    var sshPort by remember(sshPortPref) { mutableStateOf(sshPortPref) }
    var sshUsername by remember(sshUsernamePref) { mutableStateOf(sshUsernamePref) }
    var sshPassword by remember(sshPasswordPref) { mutableStateOf(sshPasswordPref) }
    var hotspotSsid by remember(hotspotSsidPref) { mutableStateOf(hotspotSsidPref) }

    var publicKey by remember { mutableStateOf(ssh.getPublicKey()) }
    val snackbar = remember { SnackbarHostState() }

    // Generate key if needed
    LaunchedEffect(Unit) {
        if (publicKey == null) {
            ssh.generateKeyPair()
            publicKey = ssh.getPublicKey()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Settings") })
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            // SSH section
            Text(
                "SSH Connection",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.primary
            )

            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = sshHost,
                    onValueChange = { sshHost = it; scope.launch { preferences.setSshHost(it) } },
                    label = { Text("SSH Host") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sshPort,
                        onValueChange = { sshPort = it; scope.launch { preferences.setSshPort(it) } },
                        label = { Text("Port") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = sshUsername,
                        onValueChange = { sshUsername = it; scope.launch { preferences.setSshUsername(it) } },
                        label = { Text("Username") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }

            ListItem(
                headlineContent = { Text("Use SSH Key Authentication") },
                trailingContent = {
                    Switch(
                        checked = sshUseKey,
                        onCheckedChange = { scope.launch { preferences.setSshUseKey(it) } }
                    )
                }
            )

            // Password field when key auth is off
            if (!sshUseKey) {
                OutlinedTextField(
                    value = sshPassword,
                    onValueChange = { sshPassword = it; scope.launch { preferences.setSshPassword(it) } },
                    label = { Text("SSH Password") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Hotspot section
            Text(
                "Hotspot",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = hotspotSsid,
                onValueChange = { hotspotSsid = it; scope.launch { preferences.setHotspotSsid(it) } },
                label = { Text("Hotspot Network Name (SSID)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Public key display
            if (sshUseKey && publicKey != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row {
                            Icon(
                                Icons.Default.VpnKey,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text("SSH Public Key", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(publicKey ?: ""))
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                            }
                        }
                        Text(
                            text = publicKey ?: "",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Copy & open GitHub to add the key
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(publicKey ?: ""))
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/ssh/new")).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Add to GitHub")
                    }
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(publicKey ?: ""))
                            scope.launch {
                                snackbar.showSnackbar("Public key copied! Paste it on GitHub")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Copy Key")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Install key on comma4 device
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                val key = publicKey ?: return@launch
                                val result = ssh.executeCommand(
                                    "mkdir -p ~/.ssh && " +
                                    "grep -qF '${key.replace("'", "\\'")}' ~/.ssh/authorized_keys 2>/dev/null || " +
                                    "echo '${key.replace("'", "\\'")}' >> ~/.ssh/authorized_keys && " +
                                    "chmod 600 ~/.ssh/authorized_keys && echo 'Key installed'"
                                )
                                snackbar.showSnackbar(result.trim().ifEmpty { "Key installed on comma4" })
                            } catch (e: Exception) {
                                snackbar.showSnackbar("Connect to comma4 via SSH first")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("Install Key on Comma4")
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
