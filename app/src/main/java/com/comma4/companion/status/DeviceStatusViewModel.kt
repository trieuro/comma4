package com.comma4.companion.status

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.comma4.companion.ssh.SshConnectionManager
import com.comma4.companion.ssh.SshState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class DeviceStatusViewModel(application: Application) : AndroidViewModel(application) {

    private val ssh = SshConnectionManager.init(application)
    private val poller = DeviceStatusPoller(ssh)

    private val _status = MutableStateFlow(DeviceStatus())
    val status: StateFlow<DeviceStatus> = _status

    val sshState: StateFlow<SshState> = ssh.state

    init {
        viewModelScope.launch {
            poller.poll().collect { _status.value = it }
        }
    }
}
