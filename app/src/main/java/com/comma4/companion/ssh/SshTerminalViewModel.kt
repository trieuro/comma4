package com.comma4.companion.ssh

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.comma4.companion.settings.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream

class SshTerminalViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = AppPreferences(application)
    private val ssh = SshConnectionManager.init(application)

    private var shellInput: InputStream? = null
    private var shellOutput: OutputStream? = null
    private var readJob: Job? = null

    val connectionState: StateFlow<SshState> = ssh.state
    val errorMessage: StateFlow<String?> = ssh.errorMessage

    private val _terminalOutput = MutableStateFlow("")
    val terminalOutput: StateFlow<String> = _terminalOutput

    private val _commandInput = MutableStateFlow("")
    val commandInput: StateFlow<String> = _commandInput

    fun updateCommandInput(text: String) {
        _commandInput.value = text
    }

    fun connect() {
        viewModelScope.launch {
            val host = preferences.sshHost.first()
            val port = preferences.sshPort.first().toIntOrNull() ?: 8022
            val username = preferences.sshUsername.first()
            val password = preferences.sshPassword.first()
            val useKey = preferences.sshUseKey.first()

            ssh.generateKeyPair()
            ssh.connect(host, port, username, password, useKey)

            if (ssh.state.value == SshState.CONNECTED) {
                openShell()
            }
        }
    }

    private fun openShell() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (input, output) = ssh.openShell()
                shellInput = input
                shellOutput = output
                startReading(input)
            } catch (e: Exception) {
                appendOutput("\r\n[Error opening shell: ${e.message}]\r\n")
            }
        }
    }

    private fun startReading(input: InputStream) {
        readJob?.cancel()
        readJob = viewModelScope.launch(Dispatchers.IO) {
            val buffer = ByteArray(4096)
            try {
                while (isActive) {
                    val bytesRead = input.read(buffer)
                    if (bytesRead == -1) break
                    val text = String(buffer, 0, bytesRead)
                    appendOutput(text)
                }
            } catch (_: Exception) {
                // Stream closed
            }
            appendOutput("\r\n[Connection closed]\r\n")
        }
    }

    fun sendCommand(command: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                shellOutput?.let {
                    it.write("$command\n".toByteArray())
                    it.flush()
                }
            } catch (e: Exception) {
                appendOutput("\r\n[Error: ${e.message}]\r\n")
            }
        }
        _commandInput.value = ""
    }

    fun disconnect() {
        readJob?.cancel()
        shellInput = null
        shellOutput = null
        ssh.disconnect()
        _terminalOutput.value = ""
    }

    private fun appendOutput(text: String) {
        _terminalOutput.value += text
        // Trim if output gets too large
        if (_terminalOutput.value.length > 50_000) {
            _terminalOutput.value = _terminalOutput.value.takeLast(40_000)
        }
    }

    override fun onCleared() {
        super.onCleared()
        disconnect()
    }
}
