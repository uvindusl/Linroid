package com.uvindu.linroid.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.core.content.edit
import com.uvindu.linroid.data.local.LinroidDatabase
import com.uvindu.linroid.data.local.toEntity
import com.uvindu.linroid.data.local.toModel
import com.uvindu.linroid.media.MediaNotificationManager
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DistroTypes
import com.uvindu.linroid.model.MprisState
import com.uvindu.linroid.model.ReceivedFile
import com.uvindu.linroid.model.RunCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Process-wide singleton managing KDE Connect discovery, TCP/TLS links,
 * incoming packets, and Room persistence so LinroidService and UI stay in sync.
 */
class ConnectionManager private constructor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("linroid_paired", Context.MODE_PRIVATE)
    private val deviceDao = LinroidDatabase.getDatabase(context).deviceDao()
    private val peerCerts = mutableMapOf<String, ByteArray>()
    private val links = mutableMapOf<String, LanLink>()
    private val discovery = LanDiscovery(context)
    private val incomingHandler = IncomingHandler(context)

    private var started = false

    private val _isDatabaseLoaded = MutableStateFlow(false)
    val isDatabaseLoaded: StateFlow<Boolean> = _isDatabaseLoaded.asStateFlow()

    private val _savedDevice = MutableStateFlow<Device?>(null)
    val savedDevice: StateFlow<Device?> = _savedDevice.asStateFlow()

    private val _devices = MutableStateFlow<List<Device>>(emptyList())
    val devices: StateFlow<List<Device>> = _devices.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _remoteClipboard = MutableStateFlow<String?>(null)
    val remoteClipboard: StateFlow<String?> = _remoteClipboard.asStateFlow()

    private val _mprisState = MutableStateFlow(MprisState())
    val mprisState: StateFlow<MprisState> = _mprisState.asStateFlow()

    private val _runCommands = MutableStateFlow<List<RunCommand>>(emptyList())
    val runCommands: StateFlow<List<RunCommand>> = _runCommands.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(prefs.getBoolean("dynamic_color", true))
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    private val _ringingFromDevice = MutableStateFlow<String?>(null)
    val ringingFromDevice: StateFlow<String?> = _ringingFromDevice.asStateFlow()

    private val _receivedFile = MutableStateFlow<ReceivedFile?>(null)
    val receivedFile: StateFlow<ReceivedFile?> = _receivedFile.asStateFlow()

    private val _tailscaleIp = MutableStateFlow(prefs.getString("tailscale_ip", null))
    val tailscaleIp: StateFlow<String?> = _tailscaleIp.asStateFlow()

    val phoneName: String = DeviceIdentity.getDeviceName(context)
    val phoneId: String = DeviceIdentity.getDeviceId(context)

    private val mediaNotification = MediaNotificationManager(context) { action ->
        val active = _savedDevice.value ?: _devices.value.firstOrNull { it.isPaired }
            ?: return@MediaNotificationManager
        sendMprisAction(active, action)
    }

    private val lanServer = LanServer(
        context = context,
        expectedPeerCertProvider = { deviceId -> getSavedCert(deviceId) },
        onPeerCert = { deviceId, cert -> peerCerts[deviceId] = cert },
        onDeviceDiscovered = { device -> discovery.registerDiscoveredDevice(device) },
        onLinkAccepted = { deviceId, link ->
            links[deviceId]?.close()
            links[deviceId] = link
            _savedDevice.value?.let { saved ->
                if (saved.id == deviceId && !saved.isReachable) {
                    _savedDevice.value = saved.copy(isReachable = true)
                }
            }
        },
        onPacketReceived = { deviceId, deviceName, packet ->
            handlePacket(deviceId, deviceName, packet)
        },
        onDisconnected = { deviceId ->
            links.remove(deviceId)
            _savedDevice.value?.let { saved ->
                if (saved.id == deviceId && _devices.value.none { it.id == deviceId }) {
                    _savedDevice.value = saved.copy(isReachable = false)
                }
            }
        }
    )

    fun start() {
        if (started) return
        started = true

        lanServer.start(scope)
        discovery.start(scope)
        discovery.broadcastIdentity(scope)
        _tailscaleIp.value?.let { discovery.probeHost(it, scope) }

        scope.launch {
            deviceDao.getDeviceDetails().collect { entity ->
                val currentSaved = _savedDevice.value
                val discovered = _devices.value.find { it.id == entity?.id }
                _savedDevice.value = entity?.toModel()?.copy(
                    isReachable = (discovered?.isReachable == true) ||
                        (entity.id in links && links[entity.id]?.isConnected == true),
                    batteryLevel = discovered?.batteryLevel ?: currentSaved?.batteryLevel,
                    isCharging = discovered?.isCharging ?: (currentSaved?.isCharging ?: false)
                )
                _isDatabaseLoaded.value = true
            }
        }

        scope.launch {
            discovery.discoveredDevices.collect { deviceMap ->
                val currentById = _devices.value.associateBy { it.id }
                _devices.value = deviceMap.values.map { device ->
                    val prev = currentById[device.id]
                    device.copy(
                        isPaired = isDevicePaired(device.id),
                        batteryLevel = prev?.batteryLevel,
                        isCharging = prev?.isCharging ?: false
                    )
                }

                _savedDevice.value?.let { saved ->
                    val online = deviceMap[saved.id]
                    val wasReachable = saved.isReachable
                    val hasActiveLink = links[saved.id]?.isConnected == true
                    val nowReachable = (online != null) || hasActiveLink
                    _savedDevice.value = saved.copy(
                        ipAddress = online?.ipAddress ?: saved.ipAddress,
                        isReachable = nowReachable
                    )
                    if (nowReachable && !wasReachable) {
                        getOrConnectLink(_savedDevice.value!!)?.requestBattery()
                    }
                }
            }
        }
    }

    fun refresh() {
        discovery.broadcastIdentity(scope)
        _tailscaleIp.value?.let { discovery.probeHost(it, scope) }
        scope.launch {
            val target = _savedDevice.value
            if (target != null) {
                getOrConnectLink(target)?.requestBattery()
            } else {
                _devices.value.filter { it.isPaired }.forEach { device ->
                    getOrConnectLink(device)?.requestBattery()
                }
            }
        }
    }

    fun setTailscaleIp(ip: String) {
        val clean = ip.trim()
        prefs.edit {
            if (clean.isEmpty()) remove("tailscale_ip") else putString("tailscale_ip", clean)
        }
        _tailscaleIp.value = clean.ifEmpty { null }
        if (clean.isNotEmpty()) {
            discovery.probeHost(clean, scope)
            _statusMessage.value = "Probing $clean over Tailscale…"
        }
    }

    fun probeManualIp(ip: String) {
        val clean = ip.trim()
        if (clean.isEmpty()) return
        prefs.edit { putString("tailscale_ip", clean) }
        _tailscaleIp.value = clean
        discovery.probeHost(clean, scope)
        _statusMessage.value = "Scanning $clean…"
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun stopRinging() {
        incomingHandler.stopRinging()
        _ringingFromDevice.value = null
    }

    fun clearReceivedFile() {
        _receivedFile.value = null
    }

    fun handleNotificationIntent(intent: Intent?) {
        val action = intent?.getStringExtra(IncomingHandler.EXTRA_ACTION) ?: return
        intent.removeExtra(IncomingHandler.EXTRA_ACTION)
        when (action) {
            IncomingHandler.ACTION_FIND_PHONE -> {
                val name = intent.getStringExtra(IncomingHandler.EXTRA_DEVICE_NAME) ?: "Linux"
                _ringingFromDevice.value = name
            }
            IncomingHandler.ACTION_OPEN_FILE -> {
                val name = intent.getStringExtra(IncomingHandler.EXTRA_FILE_NAME) ?: return
                val uriStr = intent.getStringExtra(IncomingHandler.EXTRA_FILE_URI) ?: return
                val mime = intent.getStringExtra(IncomingHandler.EXTRA_FILE_MIME) ?: "*/*"
                _receivedFile.value = ReceivedFile(name = name, uri = Uri.parse(uriStr), mimeType = mime)
            }
        }
    }

    fun savePairedDevice(device: Device, distro: DistroTypes = DistroTypes.Omarchy) {
        scope.launch {
            val entity = device.copy(linuxDistro = distro, isPaired = true).toEntity()
            deviceDao.insertDevice(entity)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit { putBoolean("dynamic_color", enabled) }
        _dynamicColorEnabled.value = enabled
    }

    fun updateSavedDistro(distro: DistroTypes) {
        val saved = _savedDevice.value ?: return
        scope.launch {
            deviceDao.updateDistro(saved.id, distro)
            _statusMessage.value = "Distro updated to ${distro.name}"
        }
    }

    fun pairDevice(device: Device) {
        scope.launch {
            val link = getOrConnectLink(device) ?: return@launch
            if (link.requestPair()) {
                _statusMessage.value = "Pairing request sent to ${device.name}. Accept on Linux!"
            } else {
                _statusMessage.value = "Failed to send pairing request"
            }
        }
    }

    fun unpairDevice(device: Device) {
        scope.launch {
            links[device.id]?.unpair()
            links[device.id]?.close()
            links.remove(device.id)
            setPaired(device.id, false)
            deviceDao.deleteDevice(device.id)
            _statusMessage.value = "Unpaired from ${device.name}"
        }
    }

    fun pingDevice(device: Device) {
        scope.launch {
            val link = getOrConnectLink(device) ?: return@launch
            if (link.sendPing()) {
                _statusMessage.value = "Ping sent to ${device.name}!"
            } else {
                _statusMessage.value = "Ping failed"
            }
        }
    }

    fun sendClipboard(device: Device, content: String) {
        if (content.isBlank()) return
        scope.launch {
            val link = getOrConnectLink(device) ?: return@launch
            if (link.sendClipboard(content)) {
                _statusMessage.value = "Clipboard sent to ${device.name}"
            } else {
                _statusMessage.value = "Failed to send clipboard"
            }
        }
    }

    fun sendTextOrUrl(device: Device, input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            val link = getOrConnectLink(device) ?: return@launch
            val isUrl = trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            val ok = if (isUrl) link.sendUrl(trimmed) else link.sendText(trimmed)
            _statusMessage.value = if (ok) {
                if (isUrl) "URL opened on ${device.name}" else "Text sent to ${device.name}"
            } else {
                "Failed to share"
            }
        }
    }

    fun sendFile(device: Device, uri: Uri) {
        scope.launch {
            val link = getOrConnectLink(device) ?: return@launch
            _statusMessage.value = "Sending file to ${device.name}…"
            val ok = link.sendFile(uri)
            _statusMessage.value = if (ok) {
                "File sent to ${device.name}!"
            } else {
                "Failed to send file"
            }
        }
    }

    fun sendMouseMove(device: Device, dx: Float, dy: Float) {
        scope.launch { getOrConnectLink(device)?.sendMouseMove(dx, dy) }
    }

    fun sendMouseClick(device: Device, clickType: String) {
        scope.launch { getOrConnectLink(device)?.sendMouseClick(clickType) }
    }

    fun sendMouseScroll(device: Device, dy: Float) {
        scope.launch { getOrConnectLink(device)?.sendMouseScroll(dy) }
    }

    fun sendRemoteKey(device: Device, text: String) {
        if (text.isEmpty()) return
        scope.launch { getOrConnectLink(device)?.sendKey(text) }
    }

    fun sendRemoteSpecialKey(device: Device, code: Int) {
        scope.launch { getOrConnectLink(device)?.sendSpecialKey(code) }
    }

    fun loadMprisPlayers(device: Device) {
        scope.launch {
            getOrConnectLink(device)?.apply {
                requestMprisPlayers()
                requestSystemVolumeSinks()
            }
        }
    }

    fun selectMprisPlayer(device: Device, player: String) {
        _mprisState.value = _mprisState.value.copy(selectedPlayer = player)
        scope.launch { getOrConnectLink(device)?.requestMprisStatus(player) }
    }

    fun sendMprisAction(device: Device, action: String) {
        val player = _mprisState.value.selectedPlayer ?: return
        scope.launch { getOrConnectLink(device)?.sendMprisAction(player, action) }
    }

    fun setMprisVolume(device: Device, percent: Int) {
        val state = _mprisState.value
        val sinkName = state.systemSinkName
        if (sinkName != null) {
            val raw = ((percent.coerceIn(0, 100) / 100.0) * state.systemMaxVolume).toInt()
            _mprisState.value = state.copy(systemVolume = percent)
            scope.launch { getOrConnectLink(device)?.setSystemVolume(sinkName, raw) }
        } else {
            val player = state.selectedPlayer ?: return
            _mprisState.value = state.copy(volume = percent)
            scope.launch { getOrConnectLink(device)?.setMprisVolume(player, percent) }
        }
    }

    fun loadRunCommands(device: Device) {
        scope.launch { getOrConnectLink(device)?.requestRunCommands() }
    }

    fun executeRunCommand(device: Device, command: RunCommand) {
        scope.launch {
            val ok = getOrConnectLink(device)?.executeRunCommand(command.key) == true
            _statusMessage.value = if (ok) {
                "Ran \"${command.name}\" on ${device.name}"
            } else {
                "Failed to run command"
            }
        }
    }

    private suspend fun getOrConnectLink(device: Device): LanLink? {
        val existing = links[device.id]
        if (existing != null && existing.isConnected) return existing

        val candidates = listOfNotNull(
            device.ipAddress.takeIf { it.isNotBlank() },
            _tailscaleIp.value?.takeIf { it.isNotBlank() && it != device.ipAddress }
        )

        var lastError: Throwable? = null
        for (host in candidates) {
            val link = LanLink(
                context = context,
                deviceId = device.id,
                ipAddress = host,
                expectedPeerCert = getSavedCert(device.id),
                onPeerCert = { cert -> peerCerts[device.id] = cert },
                onPacketReceived = { packet -> handlePacket(device.id, device.name, packet) },
                onDisconnected = { links.remove(device.id) }
            )

            val result = link.connect(scope)
            if (result.isSuccess) {
                links[device.id] = link
                _savedDevice.value?.let { saved ->
                    if (saved.id == device.id && !saved.isReachable) {
                        _savedDevice.value = saved.copy(isReachable = true)
                    }
                }
                return link
            }
            lastError = result.exceptionOrNull()
        }

        val errMsg = lastError?.message.orEmpty()
        _statusMessage.value = if ("certificate mismatch" in errMsg.lowercase()) {
            "Certificate mismatch — Unpair in Settings and pair again"
        } else {
            "Connection failed: $errMsg"
        }
        return null
    }

    private fun handlePacket(deviceId: String, deviceName: String, packet: NetworkPacket) {
        when (packet.type) {
            NetworkPacket.TYPE_PAIR -> {
                val paired = packet.body.optBoolean("pair", false)
                setPaired(deviceId, paired)
                _statusMessage.value = if (paired) "Paired with $deviceName!" else "$deviceName unpaired"
            }
            NetworkPacket.TYPE_PING -> {
                val msg = packet.body.optString("message", "Ping!")
                incomingHandler.showPingNotification(deviceName, msg)
                _statusMessage.value = "$deviceName: $msg"
            }
            NetworkPacket.TYPE_FINDMYPHONE_REQUEST -> {
                val startedRing = incomingHandler.startRinging(deviceName)
                _ringingFromDevice.value = if (startedRing) deviceName else null
            }
            NetworkPacket.TYPE_SHARE_REQUEST -> {
                val link = links[deviceId]
                if (packet.body.has("filename") && link != null) {
                    scope.launch {
                        val received = incomingHandler.receiveIncomingFile(deviceName, packet, link)
                        if (received != null) {
                            _receivedFile.value = received
                        } else {
                            _statusMessage.value = "Failed to receive file from $deviceName"
                        }
                    }
                } else {
                    incomingHandler.handleIncomingShare(deviceName, packet)?.let {
                        _statusMessage.value = it
                    }
                }
            }
            NetworkPacket.TYPE_BATTERY -> {
                val charge = packet.body.optInt("currentCharge", -1)
                val charging = packet.body.optBoolean("isCharging", false)
                if (charge >= 0) {
                    _devices.value = _devices.value.map {
                        if (it.id == deviceId) it.copy(batteryLevel = charge, isCharging = charging) else it
                    }
                    _savedDevice.value?.let { saved ->
                        if (saved.id == deviceId) {
                            _savedDevice.value = saved.copy(batteryLevel = charge, isCharging = charging)
                        }
                    }
                }
            }
            NetworkPacket.TYPE_CLIPBOARD,
            NetworkPacket.TYPE_CLIPBOARD_CONNECT -> {
                val content = packet.body.optString("content", "")
                if (content.isNotEmpty()) {
                    _remoteClipboard.value = content
                    incomingHandler.copyToClipboard(content)
                }
            }
            NetworkPacket.TYPE_RUNCOMMAND -> {
                val raw = packet.body.optString("commandList", "")
                if (raw.isNotBlank()) {
                    try {
                        val json = JSONObject(raw)
                        val parsed = buildList {
                            val keys = json.keys()
                            while (keys.hasNext()) {
                                val key = keys.next()
                                val item = json.optJSONObject(key) ?: continue
                                add(
                                    RunCommand(
                                        key = key,
                                        name = item.optString("name", key),
                                        command = item.optString("command", "")
                                    )
                                )
                            }
                        }.sortedBy { it.name.lowercase() }
                        _runCommands.value = parsed
                    } catch (_: Exception) {
                    }
                }
            }
            NetworkPacket.TYPE_MPRIS -> {
                val body = packet.body
                val current = _mprisState.value
                if (body.has("playerList")) {
                    val arr = body.optJSONArray("playerList")
                    val players = buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val name = arr.optString(i, "")
                                if (name.isNotBlank()) add(name)
                            }
                        }
                    }
                    val activePlayer = current.selectedPlayer?.takeIf { it in players } ?: players.firstOrNull()
                    _mprisState.value = current.copy(players = players, selectedPlayer = activePlayer)
                    if (activePlayer != null) {
                        scope.launch { links[deviceId]?.requestMprisStatus(activePlayer) }
                    }
                } else {
                    val player = body.optString("player", "")
                    val port = packet.payloadTransferInfo?.optInt("port", -1) ?: -1
                    val size = packet.payloadSize ?: -1L
                    if (body.optBoolean("transferringAlbumArt", false) && port > 0 && size > 0) {
                        scope.launch {
                            val bytes = links[deviceId]?.receivePayload(port, size)
                            if (bytes != null) {
                                val updated = _mprisState.value.copy(albumArtBytes = bytes)
                                _mprisState.value = updated
                                mediaNotification.update(updated)
                            }
                        }
                    } else if (player.isNotBlank() && (current.selectedPlayer == null || current.selectedPlayer == player)) {
                        val newArtUrl = if (body.has("albumArtUrl")) body.optString("albumArtUrl", "") else current.albumArtUrl
                        val artChanged = newArtUrl.isNotBlank() && newArtUrl != current.albumArtUrl
                        val updated = current.copy(
                            selectedPlayer = player,
                            title = if (body.has("title")) body.optString("title", "") else current.title,
                            artist = if (body.has("artist")) body.optString("artist", "") else current.artist,
                            isPlaying = if (body.has("isPlaying")) body.optBoolean("isPlaying", false) else current.isPlaying,
                            volume = if (body.has("volume")) body.optInt("volume", current.volume) else current.volume,
                            albumArtUrl = newArtUrl,
                            albumArtBytes = if (newArtUrl.isBlank()) null else current.albumArtBytes
                        )
                        _mprisState.value = updated
                        mediaNotification.update(updated)
                        if (artChanged) {
                            scope.launch { links[deviceId]?.requestAlbumArt(player, newArtUrl) }
                        }
                    }
                }
            }
            NetworkPacket.TYPE_SYSTEMVOLUME -> {
                val body = packet.body
                val current = _mprisState.value
                if (body.has("sinkList")) {
                    val arr = body.optJSONArray("sinkList")
                    var chosen: JSONObject? = null
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            if (chosen == null || item.optBoolean("enabled", false)) {
                                chosen = item
                                if (item.optBoolean("enabled", false)) break
                            }
                        }
                    }
                    if (chosen != null) {
                        val maxVol = chosen.optInt("maxVolume", 100).coerceAtLeast(1)
                        val rawVol = chosen.optInt("volume", 0)
                        val pct = ((rawVol.toDouble() / maxVol) * 100.0).toInt().coerceIn(0, 100)
                        _mprisState.value = current.copy(
                            systemSinkName = chosen.optString("name", ""),
                            systemSinkLabel = chosen.optString("description", ""),
                            systemVolume = pct,
                            systemMaxVolume = maxVol
                        )
                    }
                } else if (body.has("name") && body.optString("name") == current.systemSinkName) {
                    val rawVol = body.optInt("volume", -1)
                    if (rawVol >= 0) {
                        val pct = ((rawVol.toDouble() / current.systemMaxVolume.coerceAtLeast(1)) * 100.0)
                            .toInt().coerceIn(0, 100)
                        _mprisState.value = current.copy(systemVolume = pct)
                    }
                }
            }
        }
    }

    private fun isDevicePaired(deviceId: String): Boolean = prefs.getBoolean("paired_$deviceId", false)

    private fun getSavedCert(deviceId: String): ByteArray? {
        if (!isDevicePaired(deviceId)) return null
        val b64 = prefs.getString("cert_$deviceId", null) ?: return null
        return Base64.decode(b64, Base64.NO_WRAP)
    }

    private fun setPaired(deviceId: String, paired: Boolean) {
        prefs.edit {
            putBoolean("paired_$deviceId", paired)
            if (paired) {
                peerCerts[deviceId]?.let { putString("cert_$deviceId", Base64.encodeToString(it, Base64.NO_WRAP)) }
            } else {
                remove("cert_$deviceId")
            }
        }
        _devices.value = _devices.value.map {
            if (it.id == deviceId) it.copy(isPaired = paired) else it
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: ConnectionManager? = null

        fun getInstance(context: Context): ConnectionManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ConnectionManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    fun mirrorNotification(
        id: String,
        appName: String,
        title: String,
        text: String,
        isClearable: Boolean,
        timeMillis: Long,
        iconPng: ByteArray? = null
    ) {
        val target = _savedDevice.value ?: _devices.value.firstOrNull { it.isPaired } ?: return
        scope.launch {
            getOrConnectLink(target)?.sendNotification(
                id = id,
                appName = appName,
                title = title,
                text = text,
                isClearable = isClearable,
                timeMillis = timeMillis,
                iconPng = iconPng
            )
        }
    }

    fun cancelMirrorNotification(id: String) {
        val target = _savedDevice.value ?: _devices.value.firstOrNull { it.isPaired } ?: return
        scope.launch {
            getOrConnectLink(target)?.cancelNotification(id)
        }
    }
}
