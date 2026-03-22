package com.comma4.companion.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.comma4.companion.ssh.SshState
import com.comma4.companion.status.DeviceStatusViewModel
import com.comma4.companion.ui.components.StatusCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DeviceStatusViewModel = viewModel()
) {
    val status by viewModel.status.collectAsState()
    val sshState by viewModel.sshState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("sunnypilot Dashboard") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (sshState != SshState.CONNECTED) {
                Text(
                    text = "Connect via SSH to see device status",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            StatusCard(
                title = "sunnypilot",
                value = status.sunnypilotState,
                icon = Icons.Default.PlayArrow
            )
            StatusCard(
                title = "Version",
                value = status.sunnypilotVersion,
                icon = Icons.Default.Info
            )
            StatusCard(
                title = "Thermal Status",
                value = status.thermalStatus,
                icon = Icons.Default.DeviceThermostat
            )
            StatusCard(
                title = "CPU Temperature",
                value = status.temperature,
                icon = Icons.Default.DeviceThermostat
            )
            StatusCard(
                title = "Storage",
                value = status.storageUsage,
                icon = Icons.Default.SdStorage
            )
            StatusCard(
                title = "Memory",
                value = status.memoryUsage,
                icon = Icons.Default.Memory
            )
            StatusCard(
                title = "Uptime",
                value = status.uptime,
                icon = Icons.Default.Timer
            )
            StatusCard(
                title = "Panda",
                value = status.pandaState,
                icon = Icons.Default.Usb
            )
            StatusCard(
                title = "Drives",
                value = status.driveCount,
                icon = Icons.Default.Folder
            )
            StatusCard(
                title = "Network",
                value = status.networkInfo,
                icon = Icons.Default.Cloud
            )
            StatusCard(
                title = "GPS",
                value = status.gpsStatus,
                icon = Icons.Default.MyLocation
            )
            StatusCard(
                title = "Kernel",
                value = status.kernelVersion,
                icon = Icons.Default.Widgets
            )
        }
    }
}
