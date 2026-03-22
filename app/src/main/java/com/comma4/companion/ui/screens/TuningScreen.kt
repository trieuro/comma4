package com.comma4.companion.ui.screens

import android.app.Application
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.comma4.companion.ssh.SshConnectionManager
import com.comma4.companion.ssh.SshState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val LONG_MPC_PATH = "/data/openpilot/selfdrive/controls/lib/longitudinal_mpc_lib/long_mpc.py"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TuningScreen() {
    val context = LocalContext.current.applicationContext as Application
    val ssh = SshConnectionManager.init(context)
    val sshState by ssh.state.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    // Current values
    var tFollowRelaxed by remember { mutableFloatStateOf(1.75f) }
    var tFollowStandard by remember { mutableFloatStateOf(1.45f) }
    var tFollowAggressive by remember { mutableFloatStateOf(1.25f) }
    var xEgoObstacleCost by remember { mutableFloatStateOf(3.0f) }
    var aChangeCost by remember { mutableFloatStateOf(200.0f) }
    var comfortBrake by remember { mutableFloatStateOf(2.5f) }
    var stopDistance by remember { mutableFloatStateOf(6.0f) }
    var dangerZoneCost by remember { mutableFloatStateOf(100.0f) }
    var leadDangerFactor by remember { mutableFloatStateOf(0.75f) }
    var jEgoCost by remember { mutableFloatStateOf(5.0f) }

    var loaded by remember { mutableStateOf(false) }
    var hasChanges by remember { mutableStateOf(false) }

    // Load current values from device
    LaunchedEffect(sshState) {
        if (sshState == SshState.CONNECTED && !loaded) {
            try {
                val content = ssh.executeCommand("cat $LONG_MPC_PATH")
                tFollowRelaxed = extractFloat(content, "relaxed", "return", 1.75f)
                tFollowStandard = extractFloat(content, "standard", "return", 1.45f)
                tFollowAggressive = extractFloat(content, "aggressive", "return", 1.25f)
                xEgoObstacleCost = extractConstant(content, "X_EGO_OBSTACLE_COST", 3.0f)
                aChangeCost = extractConstant(content, "A_CHANGE_COST", 200.0f)
                comfortBrake = extractConstant(content, "COMFORT_BRAKE", 2.5f)
                stopDistance = extractConstant(content, "STOP_DISTANCE", 6.0f)
                dangerZoneCost = extractConstant(content, "DANGER_ZONE_COST", 100.0f)
                leadDangerFactor = extractConstant(content, "LEAD_DANGER_FACTOR", 0.75f)
                jEgoCost = extractConstant(content, "J_EGO_COST", 5.0f)
                loaded = true
                snackbar.showSnackbar("Loaded values from device")
            } catch (e: Exception) {
                snackbar.showSnackbar("Failed to load: ${e.message}")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Longitudinal Tuning") })
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (sshState != SshState.CONNECTED) {
                Text(
                    text = "Connect via SSH first to tune parameters",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            if (!loaded && sshState == SshState.CONNECTED) {
                Text(
                    text = "Loading current values from device...",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            if (!loaded) return@Column

            // Following Distance
            SectionHeader("Following Distance (seconds)")
            Text(
                "Higher = more distance, brakes earlier",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            TuningSlider(
                label = "Relaxed",
                value = tFollowRelaxed,
                range = 1.0f..3.0f,
                step = 0.05f,
                unit = "s",
                defaultValue = 1.75f,
                onValueChange = { tFollowRelaxed = it; hasChanges = true }
            )
            TuningSlider(
                label = "Standard",
                value = tFollowStandard,
                range = 0.8f..2.5f,
                step = 0.05f,
                unit = "s",
                defaultValue = 1.45f,
                onValueChange = { tFollowStandard = it; hasChanges = true }
            )
            TuningSlider(
                label = "Aggressive",
                value = tFollowAggressive,
                range = 0.5f..2.0f,
                step = 0.05f,
                unit = "s",
                defaultValue = 1.25f,
                onValueChange = { tFollowAggressive = it; hasChanges = true }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Braking Behavior
            SectionHeader("Braking Behavior")

            TuningSlider(
                label = "Obstacle Cost",
                value = xEgoObstacleCost,
                range = 1.0f..10.0f,
                step = 0.5f,
                unit = "",
                defaultValue = 3.0f,
                description = "Higher = reacts to lead car earlier",
                onValueChange = { xEgoObstacleCost = it; hasChanges = true }
            )
            TuningSlider(
                label = "Accel Change Cost",
                value = aChangeCost,
                range = 50.0f..500.0f,
                step = 10.0f,
                unit = "",
                defaultValue = 200.0f,
                description = "Higher = smoother braking transitions",
                onValueChange = { aChangeCost = it; hasChanges = true }
            )
            TuningSlider(
                label = "Comfort Brake",
                value = comfortBrake,
                range = 1.0f..4.0f,
                step = 0.1f,
                unit = "m/s²",
                defaultValue = 2.5f,
                description = "Used in follow distance formula",
                onValueChange = { comfortBrake = it; hasChanges = true }
            )
            TuningSlider(
                label = "Jerk Cost",
                value = jEgoCost,
                range = 1.0f..15.0f,
                step = 0.5f,
                unit = "",
                defaultValue = 5.0f,
                description = "Higher = less jerky braking",
                onValueChange = { jEgoCost = it; hasChanges = true }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Safety Margins
            SectionHeader("Safety Margins")

            TuningSlider(
                label = "Stop Distance",
                value = stopDistance,
                range = 3.0f..12.0f,
                step = 0.5f,
                unit = "m",
                defaultValue = 6.0f,
                description = "Min gap when stopped behind a car",
                onValueChange = { stopDistance = it; hasChanges = true }
            )
            TuningSlider(
                label = "Danger Zone Cost",
                value = dangerZoneCost,
                range = 25.0f..300.0f,
                step = 5.0f,
                unit = "",
                defaultValue = 100.0f,
                description = "Higher = stronger reaction inside danger zone",
                onValueChange = { dangerZoneCost = it; hasChanges = true }
            )
            TuningSlider(
                label = "Lead Danger Factor",
                value = leadDangerFactor,
                range = 0.5f..1.0f,
                step = 0.05f,
                unit = "",
                defaultValue = 0.75f,
                description = "Higher = danger zone triggers earlier",
                onValueChange = { leadDangerFactor = it; hasChanges = true }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                applyChanges(
                                    ssh, tFollowRelaxed, tFollowStandard, tFollowAggressive,
                                    xEgoObstacleCost, aChangeCost, comfortBrake, stopDistance,
                                    dangerZoneCost, leadDangerFactor, jEgoCost
                                )
                                hasChanges = false
                                snackbar.showSnackbar("Applied! Restart sunnypilot from Actions to take effect.")
                            } catch (e: Exception) {
                                snackbar.showSnackbar("Error: ${e.message}")
                            }
                        }
                    },
                    enabled = sshState == SshState.CONNECTED && hasChanges,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("Apply")
                }
                OutlinedButton(
                    onClick = {
                        tFollowRelaxed = 1.75f; tFollowStandard = 1.45f; tFollowAggressive = 1.25f
                        xEgoObstacleCost = 3.0f; aChangeCost = 200.0f; comfortBrake = 2.5f
                        stopDistance = 6.0f; dangerZoneCost = 100.0f; leadDangerFactor = 0.75f
                        jEgoCost = 5.0f; hasChanges = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("Stock Defaults")
                }
            }

            // Apply & Restart button
            Button(
                onClick = {
                    scope.launch {
                        try {
                            applyChanges(
                                ssh, tFollowRelaxed, tFollowStandard, tFollowAggressive,
                                xEgoObstacleCost, aChangeCost, comfortBrake, stopDistance,
                                dangerZoneCost, leadDangerFactor, jEgoCost
                            )
                            ssh.executeCommand("pkill -f manager.py; sleep 2; cd /data/openpilot && nohup ./launch_openpilot.sh > /dev/null 2>&1 &")
                            hasChanges = false
                            snackbar.showSnackbar("Applied and sunnypilot restarting!")
                        } catch (e: Exception) {
                            snackbar.showSnackbar("Error: ${e.message}")
                        }
                    }
                },
                enabled = sshState == SshState.CONNECTED && hasChanges,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary
                )
            ) {
                Text("Apply & Restart sunnypilot")
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun TuningSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    unit: String,
    defaultValue: Float,
    description: String? = null,
    onValueChange: (Float) -> Unit
) {
    val steps = ((range.endInclusive - range.start) / step).roundToInt() - 1

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = formatValue(value, step) + if (unit.isNotEmpty()) " $unit" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (value != defaultValue) FontWeight.Bold else FontWeight.Normal,
                    color = if (value != defaultValue) MaterialTheme.colorScheme.primary
                           else MaterialTheme.colorScheme.onSurface
                )
            }
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Slider(
                value = value,
                onValueChange = { onValueChange(snapToStep(it, step, range)) },
                valueRange = range,
                steps = steps
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    formatValue(range.start, step),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "default: ${formatValue(defaultValue, step)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    formatValue(range.endInclusive, step),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatValue(value: Float, step: Float): String {
    return if (step >= 1.0f) value.roundToInt().toString()
    else if (step >= 0.1f) "%.1f".format(value)
    else "%.2f".format(value)
}

private fun snapToStep(value: Float, step: Float, range: ClosedFloatingPointRange<Float>): Float {
    val snapped = (((value - range.start) / step).roundToInt() * step + range.start)
    return snapped.coerceIn(range)
}

private fun extractConstant(content: String, name: String, default: Float): Float {
    val regex = Regex("""$name\s*=\s*([0-9.]+)""")
    return regex.find(content)?.groupValues?.get(1)?.toFloatOrNull() ?: default
}

private fun extractFloat(content: String, personality: String, keyword: String, default: Float): Float {
    // Look for the return value after the personality check
    val lines = content.lines()
    for (i in lines.indices) {
        if (lines[i].contains(personality, ignoreCase = true) &&
            (lines[i].contains("==") || lines[i].contains("personality"))) {
            // Look at next few lines for return
            for (j in i..minOf(i + 3, lines.lastIndex)) {
                if (lines[j].contains(keyword)) {
                    val num = Regex("""([0-9]+\.?[0-9]*)""").find(lines[j])
                    return num?.groupValues?.get(1)?.toFloatOrNull() ?: default
                }
            }
        }
    }
    return default
}

private suspend fun applyChanges(
    ssh: SshConnectionManager,
    tFollowRelaxed: Float, tFollowStandard: Float, tFollowAggressive: Float,
    xEgoObstacleCost: Float, aChangeCost: Float, comfortBrake: Float,
    stopDistance: Float, dangerZoneCost: Float, leadDangerFactor: Float,
    jEgoCost: Float
) {
    // Use sed to replace values in long_mpc.py
    val commands = listOf(
        // T_FOLLOW values - replace the return values after personality checks
        sedAfterMatch("relaxed", "return", "%.2f".format(tFollowRelaxed)),
        sedAfterMatch("standard", "return", "%.2f".format(tFollowStandard)),
        sedAfterMatch("aggressive", "return", "%.2f".format(tFollowAggressive)),
        // Constants
        sedConstant("X_EGO_OBSTACLE_COST", "%.1f".format(xEgoObstacleCost)),
        sedConstant("A_CHANGE_COST", "%.1f".format(aChangeCost)),
        sedConstant("COMFORT_BRAKE", "%.1f".format(comfortBrake)),
        sedConstant("STOP_DISTANCE", "%.1f".format(stopDistance)),
        sedConstant("DANGER_ZONE_COST", "%.1f".format(dangerZoneCost)),
        sedConstant("LEAD_DANGER_FACTOR", "%.2f".format(leadDangerFactor)),
        sedConstant("J_EGO_COST", "%.1f".format(jEgoCost))
    )

    // Backup first
    ssh.executeCommand("cp $LONG_MPC_PATH ${LONG_MPC_PATH}.bak 2>/dev/null")
    ssh.executeCommand(commands.joinToString(" && "))
}

private fun sedConstant(name: String, value: String): String {
    return """sed -i "s/\($name\s*=\s*\)[0-9.]\+/\1$value/" $LONG_MPC_PATH"""
}

private fun sedAfterMatch(personality: String, keyword: String, value: String): String {
    // Use sed to find the personality line and replace the return value on the next line(s)
    return """sed -i "/$personality/,/$keyword/{s/\($keyword\s\+\)[0-9.]\+/\1$value/}" $LONG_MPC_PATH"""
}
