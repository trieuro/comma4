package com.comma4.companion.status

import com.comma4.companion.ssh.SshConnectionManager
import com.comma4.companion.ssh.SshState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

data class DeviceStatus(
    val temperature: String = "—",
    val storageUsage: String = "—",
    val uptime: String = "—",
    val sunnypilotState: String = "—",
    val networkInfo: String = "—",
    val gpsStatus: String = "—",
    val kernelVersion: String = "—",
    val memoryUsage: String = "—",
    val sunnypilotVersion: String = "—",
    val thermalStatus: String = "—",
    val driveCount: String = "—",
    val pandaState: String = "—"
)

class DeviceStatusPoller(private val ssh: SshConnectionManager) {

    fun poll(intervalMs: Long = 5_000): Flow<DeviceStatus> = flow {
        while (true) {
            if (ssh.state.value == SshState.CONNECTED) {
                emit(fetchStatus())
            } else {
                emit(DeviceStatus())
            }
            delay(intervalMs)
        }
    }

    private suspend fun fetchStatus(): DeviceStatus {
        return try {
            // Batch commands in a single SSH call for efficiency
            val batchResult = ssh.executeCommand("""
                echo "::TEMP::" && cat /sys/class/thermal/thermal_zone0/temp 2>/dev/null || echo "N/A"
                echo "::STORAGE::" && df -h /data 2>/dev/null | tail -1 | awk '{print $3"/"$2" ("$5" used)"}'
                echo "::UPTIME::" && uptime -p 2>/dev/null || uptime
                echo "::SP_STATE::" && pgrep -f manager.py >/dev/null 2>&1 && echo "running" || echo "stopped"
                echo "::NETWORK::" && hostname -I 2>/dev/null | awk '{print $1}'
                echo "::GPS::" && test -e /dev/gnss0 && echo "Available" || echo "Not detected"
                echo "::KERNEL::" && uname -r 2>/dev/null
                echo "::MEMORY::" && free -h 2>/dev/null | awk '/^Mem:/{print $3"/"$2}'
                echo "::SP_VERSION::" && cat /data/openpilot/common/version.h 2>/dev/null | grep -oP 'SP_VERSION "\K[^"]+' || cat /data/openpilot/selfdrive/controls/lib/lateral_planner.py 2>/dev/null | head -1 || echo "N/A"
                echo "::THERMAL::" && cat /sys/class/thermal/thermal_zone*/temp 2>/dev/null | sort -rn | head -1
                echo "::DRIVES::" && ls -d /data/media/0/realdata/20* 2>/dev/null | wc -l
                echo "::PANDA::" && ls /dev/panda* 2>/dev/null && echo "connected" || echo "not detected"
                echo "::END::"
            """.trimIndent())

            val sections = parseSections(batchResult)

            val temp = sections["TEMP"]?.let { raw ->
                val value = raw.trim().toIntOrNull()
                if (value != null) "${value / 1000}°C" else raw.trim()
            } ?: "—"

            val thermalMax = sections["THERMAL"]?.let { raw ->
                val value = raw.trim().toIntOrNull()
                if (value != null) {
                    val celsius = value / 1000
                    when {
                        celsius >= 94 -> "$celsius°C (DANGER)"
                        celsius >= 88 -> "$celsius°C (Red)"
                        celsius >= 75 -> "$celsius°C (Yellow)"
                        else -> "$celsius°C (Green)"
                    }
                } else "—"
            } ?: "—"

            val spVersion = sections["SP_VERSION"]?.trim()?.let {
                if (it.isNotBlank() && it != "N/A") it else null
            }

            // Try to get version from git if version.h didn't work
            val version = spVersion ?: try {
                ssh.executeCommand("cd /data/openpilot && git describe --tags --always 2>/dev/null").trim()
            } catch (_: Exception) { "—" }

            DeviceStatus(
                temperature = temp,
                storageUsage = sections["STORAGE"]?.trim()?.ifBlank { "—" } ?: "—",
                uptime = sections["UPTIME"]?.trim()?.ifBlank { "—" } ?: "—",
                sunnypilotState = sections["SP_STATE"]?.trim() ?: "—",
                networkInfo = sections["NETWORK"]?.trim()?.ifBlank { "—" } ?: "—",
                gpsStatus = sections["GPS"]?.trim() ?: "—",
                kernelVersion = sections["KERNEL"]?.trim()?.ifBlank { "—" } ?: "—",
                memoryUsage = sections["MEMORY"]?.trim()?.ifBlank { "—" } ?: "—",
                sunnypilotVersion = version,
                thermalStatus = thermalMax,
                driveCount = sections["DRIVES"]?.trim()?.let { "$it drives" } ?: "—",
                pandaState = if (sections["PANDA"]?.contains("connected") == true) "Connected" else "Not detected"
            )
        } catch (e: Exception) {
            DeviceStatus(temperature = "Error: ${e.message}")
        }
    }

    private fun parseSections(output: String): Map<String, String> {
        val sections = mutableMapOf<String, String>()
        var currentKey: String? = null
        val currentValue = StringBuilder()

        for (line in output.lines()) {
            val marker = Regex("^::([A-Z_]+)::$").find(line.trim())
            if (marker != null) {
                if (currentKey != null) {
                    sections[currentKey] = currentValue.toString().trim()
                }
                currentKey = marker.groupValues[1]
                currentValue.clear()
            } else if (currentKey != null && line.trim() != "::END::") {
                if (currentValue.isNotEmpty()) currentValue.append("\n")
                currentValue.append(line)
            }
        }
        if (currentKey != null) {
            sections[currentKey] = currentValue.toString().trim()
        }
        return sections
    }
}
