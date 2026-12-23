package com.example.core.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.core.crypto.MessageCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID
import kotlin.math.pow

enum class NearbyLinkState { IDLE, ADVERTISING_SCANNING, REQUEST_SENT, INCOMING_REQUEST, CONNECTED, RECONNECTING }

data class NearbyPeer(
    val address: String,
    val anonymousToken: String,
    val alias: String,
    val rssi: Int,
    val estimatedMeters: Float,
    val lastSeenMillis: Long
)

data class IncomingNearbyMessage(
    val messageId: String,
    val peerAlias: String,
    val senderToken: String,
    val plainText: String,
    val encryptedPayload: String
)

/**
 * Real Android BLE Discovery + RFCOMM BluetoothSocket Offline Messaging +
 * Experimental Push-to-Talk Bluetooth PCM Audio Transport (~10m target depending on environment).
 * Never exposes Gmail addresses; advertises only an anonymous rotating session token.
 */
class NearbyConnectManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onIncomingMessage: (IncomingNearbyMessage) -> Unit
) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _isBluetoothAvailable = MutableStateFlow(adapter != null)
    val isBluetoothAvailable: StateFlow<Boolean> = _isBluetoothAvailable.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(adapter?.isEnabled == true)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val _linkState = MutableStateFlow(NearbyLinkState.IDLE)
    val linkState: StateFlow<NearbyLinkState> = _linkState.asStateFlow()

    private val _localToken = MutableStateFlow(MessageCrypto.generateAnonymousToken("init"))
    val localToken: StateFlow<String> = _localToken.asStateFlow()

    private val _discoveredPeers = MutableStateFlow<List<NearbyPeer>>(emptyList())
    val discoveredPeers: StateFlow<List<NearbyPeer>> = _discoveredPeers.asStateFlow()

    private val _connectedPeer = MutableStateFlow<NearbyPeer?>(null)
    val connectedPeer: StateFlow<NearbyPeer?> = _connectedPeer.asStateFlow()

    private val _pendingRequestFrom = MutableStateFlow<String?>(null)
    val pendingRequestFrom: StateFlow<String?> = _pendingRequestFrom.asStateFlow()

    private val _statusMessage = MutableStateFlow("Ready — enable Bluetooth to discover nearby users.")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _isTransmittingVoice = MutableStateFlow(false)
    val isTransmittingVoice: StateFlow<Boolean> = _isTransmittingVoice.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private var serverSocket: BluetoothServerSocket? = null
    private var activeSocket: BluetoothSocket? = null
    private var dataIn: DataInputStream? = null
    private var dataOut: DataOutputStream? = null
    private var readerJob: Job? = null
    private var serverJob: Job? = null
    private var pttJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var invisibleMode = false
    private var sessionKey: ByteArray = MessageCrypto.deriveSessionKey(SERVICE_UUID_STR)

    private val peerMap = mutableMapOf<String, NearbyPeer>()
    private var scanCallback: ScanCallback? = null
    private var advertiseCallback: AdvertiseCallback? = null

    fun refreshBluetoothState() {
        _isBluetoothAvailable.value = adapter != null
        _isBluetoothEnabled.value = try { adapter?.isEnabled == true } catch (_: SecurityException) { false }
    }

    fun hasRequiredPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun rotateAnonymousToken(seed: String) {
        _localToken.value = MessageCrypto.generateAnonymousToken(seed)
    }

    fun setInvisibleMode(invisible: Boolean) {
        invisibleMode = invisible
        if (invisible) stopAdvertising() else if (_linkState.value == NearbyLinkState.ADVERTISING_SCANNING) startAdvertising()
    }

    fun toggleMicMute() {
        _isMicMuted.value = !_isMicMuted.value
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(aliasSeed: String) {
        refreshBluetoothState()
        if (adapter == null) {
            _statusMessage.value = "Bluetooth hardware is not available on this device."
            return
        }
        if (!hasRequiredPermissions()) {
            _statusMessage.value = "Bluetooth permissions are required before scanning."
            return
        }
        if (adapter?.isEnabled != true) {
            _statusMessage.value = "Please turn on Bluetooth to start Nearby Connect."
            return
        }
        rotateAnonymousToken(aliasSeed)
        peerMap.clear()
        _discoveredPeers.value = emptyList()
        _linkState.value = NearbyLinkState.ADVERTISING_SCANNING
        _statusMessage.value = "Scanning for nearby AATIF CONNECT devices (~10m target)…"

        startRfcommServer()
        startBleScan()
        if (!invisibleMode) {
            startAdvertising()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startBleScan() {
        val scanner = adapter?.bluetoothLeScanner ?: return
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val payloadBytes = result.scanRecord?.getServiceData(ParcelUuid(SERVICE_UUID))
                val token = payloadBytes?.toString(Charsets.UTF_8)?.take(12)
                    ?: "AC-${device.address.takeLast(5).replace(":", "")}"
                val estMeters = estimateDistanceMeters(result.rssi)
                val peer = NearbyPeer(
                    address = device.address,
                    anonymousToken = token,
                    alias = "Peer $token",
                    rssi = result.rssi,
                    estimatedMeters = estMeters,
                    lastSeenMillis = System.currentTimeMillis()
                )
                peerMap[device.address] = peer
                _discoveredPeers.value = peerMap.values.sortedBy { it.estimatedMeters }
            }

            override fun onScanFailed(errorCode: Int) {
                _statusMessage.value = "BLE scan stopped (code $errorCode). Try again on a physical device."
            }
        }
        scanCallback = cb
        try {
            scanner.startScan(listOf(filter), settings, cb)
        } catch (e: Exception) {
            Log.w(TAG, "BLE scan error: ${e.message}")
            _statusMessage.value = "Could not start BLE scan: ${e.localizedMessage}"
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAdvertising() {
        val advertiser = adapter?.bluetoothLeAdvertiser ?: return
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
            .setConnectable(true)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(SERVICE_UUID))
            .addServiceData(ParcelUuid(SERVICE_UUID), _localToken.value.toByteArray(Charsets.UTF_8))
            .build()
        val cb = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                _statusMessage.value = "Visible as ${_localToken.value} (Gmail hidden)"
            }

            override fun onStartFailure(errorCode: Int) {
                Log.w(TAG, "BLE advertise failed: $errorCode")
            }
        }
        advertiseCallback = cb
        try {
            advertiser.startAdvertising(settings, data, cb)
        } catch (e: Exception) {
            Log.w(TAG, "BLE advertise exception: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopAdvertising() {
        try {
            advertiseCallback?.let { adapter?.bluetoothLeAdvertiser?.stopAdvertising(it) }
        } catch (_: Exception) {
        }
        advertiseCallback = null
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() {
        try {
            scanCallback?.let { adapter?.bluetoothLeScanner?.stopScan(it) }
        } catch (_: Exception) {
        }
        scanCallback = null
        stopAdvertising()
        if (_linkState.value == NearbyLinkState.ADVERTISING_SCANNING) {
            _linkState.value = NearbyLinkState.IDLE
            _statusMessage.value = "Discovery stopped."
        }
    }

    @SuppressLint("MissingPermission")
    private fun startRfcommServer() {
        serverJob?.cancel()
        serverJob = scope.launch(Dispatchers.IO) {
            try {
                serverSocket?.close()
                serverSocket = adapter?.listenUsingRfcommWithServiceRecord("AatifConnectNearby", SERVICE_UUID)
                while (isActive) {
                    val socket = serverSocket?.accept() ?: break
                    handleSocketConnected(socket, isInitiator = false)
                }
            } catch (e: Exception) {
                Log.d(TAG, "RFCOMM server closed: ${e.message}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun requestConnect(peer: NearbyPeer) {
        if (!hasRequiredPermissions()) return
        val btAdapter = adapter ?: return
        scope.launch(Dispatchers.IO) {
            _linkState.value = NearbyLinkState.REQUEST_SENT
            _statusMessage.value = "Connecting to ${peer.alias}…"
            try {
                btAdapter.cancelDiscovery()
                val device: BluetoothDevice = btAdapter.getRemoteDevice(peer.address)
                val socket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
                socket.connect()
                _connectedPeer.value = peer
                handleSocketConnected(socket, isInitiator = true)
                sendFrame(FRAME_HANDSHAKE, JSONObject().put("token", _localToken.value).toString())
            } catch (e: Exception) {
                _linkState.value = NearbyLinkState.ADVERTISING_SCANNING
                _statusMessage.value = "Connection failed. Pair both physical devices and retry."
            }
        }
    }

    fun acceptIncomingConnection() {
        val peerName = _pendingRequestFrom.value ?: return
        _pendingRequestFrom.value = null
        _connectedPeer.value = NearbyPeer("rfcomm", peerName, "Peer $peerName", -55, 2.0f, System.currentTimeMillis())
        _linkState.value = NearbyLinkState.CONNECTED
        _statusMessage.value = "Encrypted Bluetooth link active with $peerName"
        scope.launch(Dispatchers.IO) {
            sendFrame(FRAME_ACCEPT, _localToken.value)
        }
    }

    fun rejectIncomingConnection() {
        _pendingRequestFrom.value = null
        scope.launch(Dispatchers.IO) {
            sendFrame(FRAME_REJECT, _localToken.value)
            disconnect()
        }
    }

    private fun handleSocketConnected(socket: BluetoothSocket, isInitiator: Boolean) {
        activeSocket = socket
        dataIn = DataInputStream(BufferedInputStream(socket.inputStream))
        dataOut = DataOutputStream(BufferedOutputStream(socket.outputStream))
        sessionKey = MessageCrypto.deriveSessionKey("$SERVICE_UUID_STR:${_connectedPeer.value?.anonymousToken ?: _localToken.value}")
        if (isInitiator) {
            _linkState.value = NearbyLinkState.CONNECTED
            _statusMessage.value = "Connected via Bluetooth to ${_connectedPeer.value?.alias}"
        }
        readerJob?.cancel()
        readerJob = scope.launch(Dispatchers.IO) {
            val input = dataIn ?: return@launch
            try {
                while (isActive) {
                    val frameType = input.readByte()
                    val length = input.readInt()
                    if (length < 0 || length > MAX_FRAME_BYTES) break
                    val bytes = ByteArray(length)
                    input.readFully(bytes)
                    when (frameType) {
                        FRAME_HANDSHAKE -> {
                            val json = JSONObject(String(bytes, Charsets.UTF_8))
                            val token = json.optString("token", "Unknown")
                            _pendingRequestFrom.value = token
                            _linkState.value = NearbyLinkState.INCOMING_REQUEST
                            _statusMessage.value = "Connection request from $token"
                        }
                        FRAME_ACCEPT -> {
                            _linkState.value = NearbyLinkState.CONNECTED
                            _statusMessage.value = "Bluetooth peer accepted connection!"
                        }
                        FRAME_REJECT -> {
                            _statusMessage.value = "Peer declined the connection request."
                            disconnect()
                            break
                        }
                        FRAME_TEXT -> {
                            val json = JSONObject(String(bytes, Charsets.UTF_8))
                            val cipher = json.optString("payload", "")
                            val sender = json.optString("sender", "Peer")
                            val msgId = json.optString("id", UUID.randomUUID().toString())
                            val plain = MessageCrypto.decrypt(cipher, sessionKey)
                            onIncomingMessage(
                                IncomingNearbyMessage(
                                    messageId = msgId,
                                    peerAlias = "Peer $sender",
                                    senderToken = sender,
                                    plainText = plain,
                                    encryptedPayload = cipher
                                )
                            )
                        }
                        FRAME_AUDIO_PCM -> {
                            playIncomingAudioChunk(bytes)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "Bluetooth socket disconnected: ${e.message}")
                if (_linkState.value == NearbyLinkState.CONNECTED) {
                    _statusMessage.value = "Bluetooth link interrupted. Reconnect to resume."
                    _linkState.value = NearbyLinkState.RECONNECTING
                }
            }
        }
    }

    suspend fun sendOfflineText(messageId: String, plainText: String): Result<String> {
        val out = dataOut ?: return Result.failure(IllegalStateException("No active Bluetooth connection"))
        return try {
            val cipher = MessageCrypto.encrypt(plainText, sessionKey)
            val json = JSONObject()
                .put("id", messageId)
                .put("sender", _localToken.value)
                .put("payload", cipher)
                .toString()
            synchronized(out) {
                val payload = json.toByteArray(Charsets.UTF_8)
                out.writeByte(FRAME_TEXT.toInt())
                out.writeInt(payload.size)
                out.write(payload)
                out.flush()
            }
            Result.success(cipher)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sendFrame(frameType: Byte, text: String) {
        val out = dataOut ?: return
        try {
            val bytes = text.toByteArray(Charsets.UTF_8)
            synchronized(out) {
                out.writeByte(frameType.toInt())
                out.writeInt(bytes.size)
                out.write(bytes)
                out.flush()
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Experimental Push-to-Talk Bluetooth RFCOMM PCM audio streaming (16kHz mono 16-bit).
     * Requires physical Android devices and RECORD_AUDIO permission.
     */
    @SuppressLint("MissingPermission")
    fun startPushToTalk() {
        if (_linkState.value != NearbyLinkState.CONNECTED || _isMicMuted.value) return
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _statusMessage.value = "Microphone permission required for Push-to-Talk."
            return
        }
        val out = dataOut ?: return
        _isTransmittingVoice.value = true
        pttJob?.cancel()
        pttJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(
                AUDIO_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)
            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    AUDIO_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                recorder.startRecording()
                val buf = ByteArray(1024)
                while (isActive && _isTransmittingVoice.value && !_isMicMuted.value) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        synchronized(out) {
                            out.writeByte(FRAME_AUDIO_PCM.toInt())
                            out.writeInt(read)
                            out.write(buf, 0, read)
                            out.flush()
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Push-to-talk error: ${e.message}")
            } finally {
                try { recorder?.stop() } catch (_: Exception) {}
                recorder?.release()
                _isTransmittingVoice.value = false
            }
        }
    }

    fun stopPushToTalk() {
        _isTransmittingVoice.value = false
        pttJob?.cancel()
    }

    private fun playIncomingAudioChunk(pcm: ByteArray) {
        try {
            if (audioTrack == null) {
                val minBuf = AudioTrack.getMinBufferSize(
                    AUDIO_SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)
                audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(AUDIO_SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                audioTrack?.play()
            }
            audioTrack?.write(pcm, 0, pcm.size)
        } catch (_: Exception) {
        }
    }

    fun disconnect() {
        stopPushToTalk()
        readerJob?.cancel()
        try { activeSocket?.close() } catch (_: Exception) {}
        activeSocket = null
        dataIn = null
        dataOut = null
        _connectedPeer.value = null
        _pendingRequestFrom.value = null
        try { audioTrack?.stop(); audioTrack?.release() } catch (_: Exception) {}
        audioTrack = null
        _linkState.value = NearbyLinkState.IDLE
        _statusMessage.value = "Disconnected from Bluetooth peer."
    }

    fun release() {
        stopDiscovery()
        disconnect()
        serverJob?.cancel()
        try { serverSocket?.close() } catch (_: Exception) {}
    }

    private fun estimateDistanceMeters(rssi: Int): Float {
        val txPower = -59.0
        val ratio = (txPower - rssi) / (10.0 * 2.2)
        return 10.0.pow(ratio).toFloat().coerceIn(0.5f, 30f)
    }

    companion object {
        private const val TAG = "NearbyConnect"
        private const val SERVICE_UUID_STR = "a71fc000-2026-4a7f-9b81-aatifc000001"
        private val SERVICE_UUID: UUID = UUID.fromString(SERVICE_UUID_STR)
        private const val FRAME_HANDSHAKE: Byte = 1
        private const val FRAME_ACCEPT: Byte = 2
        private const val FRAME_REJECT: Byte = 3
        private const val FRAME_TEXT: Byte = 4
        private const val FRAME_AUDIO_PCM: Byte = 5
        private const val MAX_FRAME_BYTES = 128 * 1024
        private const val AUDIO_SAMPLE_RATE = 16000
    }
}
