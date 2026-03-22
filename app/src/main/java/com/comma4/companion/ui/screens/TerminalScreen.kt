package com.comma4.companion.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Power
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.comma4.companion.ssh.SshState
import com.comma4.companion.ssh.SshTerminalViewModel
import com.comma4.companion.ui.components.TerminalView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    viewModel: SshTerminalViewModel = viewModel()
) {
    val output by viewModel.terminalOutput.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val commandInput by viewModel.commandInput.collectAsState()
    val error by viewModel.errorMessage.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SSH Terminal") },
                actions = {
                    when (connectionState) {
                        SshState.DISCONNECTED, SshState.ERROR -> {
                            TextButton(onClick = { viewModel.connect() }) {
                                Icon(Icons.Default.Power, contentDescription = "Connect")
                                Text(" Connect")
                            }
                        }
                        SshState.CONNECTING -> {
                            Text(
                                "Connecting...",
                                modifier = Modifier.padding(end = 16.dp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        SshState.CONNECTED -> {
                            TextButton(onClick = { viewModel.disconnect() }) {
                                Icon(Icons.Default.LinkOff, contentDescription = "Disconnect")
                                Text(" Disconnect")
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            if (error != null) {
                Text(
                    text = "Error: $error",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            TerminalView(
                output = output,
                modifier = Modifier.weight(1f)
            )

            // Command input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { viewModel.updateCommandInput(it) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Enter command...") },
                    singleLine = true,
                    enabled = connectionState == SshState.CONNECTED,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = { viewModel.sendCommand(commandInput) }
                    ),
                    colors = OutlinedTextFieldDefaults.colors()
                )
                IconButton(
                    onClick = { viewModel.sendCommand(commandInput) },
                    enabled = connectionState == SshState.CONNECTED && commandInput.isNotBlank()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}
