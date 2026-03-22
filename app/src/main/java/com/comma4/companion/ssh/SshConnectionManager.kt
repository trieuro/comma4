package com.comma4.companion.ssh

import android.content.Context
import android.util.Log
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Properties

enum class SshState {
    DISCONNECTED, CONNECTING, CONNECTED, ERROR
}

class SshConnectionManager(private val context: Context) {

    private val jsch = JSch()
    private var session: Session? = null
    private var shellChannel: ChannelShell? = null

    private val _state = MutableStateFlow(SshState.DISCONNECTED)
    val state: StateFlow<SshState> = _state

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    val shellInputStream: InputStream?
        get() = shellChannel?.inputStream

    val shellOutputStream: OutputStream?
        get() = shellChannel?.outputStream

    private val keyDir: File
        get() = File(context.filesDir, "ssh_keys").also { it.mkdirs() }

    private val privateKeyFile: File
        get() = File(keyDir, "id_ed25519")

    private val publicKeyFile: File
        get() = File(keyDir, "id_ed25519.pub")

    fun getPublicKey(): String? {
        return if (publicKeyFile.exists()) publicKeyFile.readText().trim() else null
    }

    suspend fun generateKeyPair() = withContext(Dispatchers.IO) {
        // Skip if both key files exist and are non-empty
        if (privateKeyFile.exists() && privateKeyFile.length() > 0 &&
            publicKeyFile.exists() && publicKeyFile.length() > 0) {
            return@withContext
        }

        // Clean up any empty/corrupt key files
        privateKeyFile.delete()
        publicKeyFile.delete()

        try {
            Log.d(TAG, "Generating SSH key pair")
            val keyPair = com.jcraft.jsch.KeyPair.genKeyPair(jsch, com.jcraft.jsch.KeyPair.ED25519)
            keyPair.writePrivateKey(privateKeyFile.absolutePath)
            keyPair.writePublicKey(publicKeyFile.absolutePath, "comma4-companion")
            keyPair.dispose()
            Log.d(TAG, "SSH key pair generated (${privateKeyFile.length()} bytes)")
        } catch (e: Exception) {
            Log.e(TAG, "Ed25519 key generation failed, trying RSA", e)
            // Fallback to RSA if Ed25519 fails
            privateKeyFile.delete()
            publicKeyFile.delete()
            val keyPair = com.jcraft.jsch.KeyPair.genKeyPair(jsch, com.jcraft.jsch.KeyPair.RSA, 4096)
            keyPair.writePrivateKey(privateKeyFile.absolutePath)
            keyPair.writePublicKey(publicKeyFile.absolutePath, "comma4-companion")
            keyPair.dispose()
            Log.d(TAG, "RSA key pair generated (${privateKeyFile.length()} bytes)")
        }
    }

    suspend fun connect(
        host: String,
        port: Int = 8022,
        username: String = "comma",
        password: String? = null,
        useKey: Boolean = true
    ) = withContext(Dispatchers.IO) {
        if (_state.value == SshState.CONNECTED) return@withContext

        _state.value = SshState.CONNECTING
        _errorMessage.value = null

        try {
            if (useKey && privateKeyFile.exists()) {
                jsch.addIdentity(privateKeyFile.absolutePath)
            }

            val config = Properties().apply {
                put("StrictHostKeyChecking", "no")
                put("ServerAliveInterval", "15")
                put("ServerAliveCountMax", "3")
            }

            session = jsch.getSession(username, host, port).apply {
                setConfig(config)
                if (!useKey && password != null) {
                    setPassword(password)
                }
                timeout = 10_000
                connect()
            }

            _state.value = SshState.CONNECTED
            Log.d(TAG, "SSH connected to $host:$port")
        } catch (e: Exception) {
            Log.e(TAG, "SSH connection failed", e)
            _state.value = SshState.ERROR
            _errorMessage.value = e.message
            disconnect()
        }
    }

    suspend fun executeCommand(command: String): String = withContext(Dispatchers.IO) {
        val sess = session ?: throw IllegalStateException("Not connected")

        val channel = sess.openChannel("exec") as ChannelExec
        channel.setCommand(command)
        channel.inputStream = null
        channel.setErrStream(System.err)

        val input = channel.inputStream
        channel.connect(5_000)

        val output = input.bufferedReader().readText()
        channel.disconnect()
        output
    }

    suspend fun openShell(): Pair<InputStream, OutputStream> = withContext(Dispatchers.IO) {
        val sess = session ?: throw IllegalStateException("Not connected")

        shellChannel?.disconnect()
        val channel = sess.openChannel("shell") as ChannelShell
        channel.setPtyType("xterm", 80, 24, 640, 480)

        val inputStream = channel.inputStream
        val outputStream = channel.outputStream
        channel.connect(5_000)

        shellChannel = channel
        Pair(inputStream, outputStream)
    }

    fun disconnect() {
        shellChannel?.disconnect()
        shellChannel = null
        session?.disconnect()
        session = null
        _state.value = SshState.DISCONNECTED
        Log.d(TAG, "SSH disconnected")
    }

    val isConnected: Boolean
        get() = session?.isConnected == true

    companion object {
        private const val TAG = "SshConnectionManager"

        var instance: SshConnectionManager? = null
            private set

        fun init(context: Context): SshConnectionManager {
            return instance ?: SshConnectionManager(context.applicationContext).also { instance = it }
        }
    }
}
