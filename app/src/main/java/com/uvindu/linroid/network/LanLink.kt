package com.uvindu.linroid.network

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DeviceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.DataInputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket

class LanLink (
    private val context: Context,
    private val deviceId: String,
    private val ipAddress: String,
    private val tcpPort: Int = DeviceIdentity.DEFAULT_PORT,
    private val expectedPeerCert: ByteArray? = null,
    private val onPeerCert: (ByteArray) -> Unit = {},
    private val onPacketReceived: (NetworkPacket) -> Unit = {},
    private val onDisconnected: (String?) -> Unit = {}
) {
    private var sslSocket: SSLSocket? = null
    private var writer: BufferedWriter? = null
    private var readerJob: Job? = null

    val isConnected: Boolean
        get() = sslSocket?.isConnected == true && sslSocket?.isClosed == false

    /**
     * Opens a TCP connection to the Linux PC, sends our identity packet,
     * upgrades the socket to TLS, and starts listening for incoming packets.
     */
    suspend fun connect(scope: CoroutineScope): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val plainSocket = Socket()
            plainSocket.connect(InetSocketAddress(ipAddress, tcpPort), 1500)

            // Step 1: Send identity over plain TCP before TLS upgrade (KDE Connect protocol)
            val plainWriter = BufferedWriter(
                OutputStreamWriter(
                    plainSocket.getOutputStream(),
                    Charsets.UTF_8
                )
            )
            plainWriter.write(DeviceIdentity.buildIdentityPacket(context).toJsonLine())
            plainWriter.flush()

            // Step 2: Upgrade the existing TCP socket to TLS
            val sslContext = CertificationManager.createSslContext(
                context = context,
                expectedPeerCert = expectedPeerCert,
                onPeerCert = onPeerCert
            )
            val tlsSocket = (sslContext.socketFactory.createSocket(
                plainSocket,
                ipAddress,
                tcpPort,
                true
            ) as SSLSocket).apply {
                useClientMode = false
                needClientAuth = true
                startHandshake()
            }

            sslSocket = tlsSocket
            writer = BufferedWriter(OutputStreamWriter(tlsSocket.getOutputStream(), Charsets.UTF_8))

            // Step 3: Listen for incoming packets in the background
            startReader(scope, tlsSocket)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("LanLink", "Connect failed for $deviceId ($ipAddress): ${e.message}")
            close()
            Result.failure(e)
        }
    }

    /** Continuously reads newline-delimited JSON packets from the TLS stream. */
    private fun startReader(scope: CoroutineScope, socket: SSLSocket) {
        readerJob?.cancel()
        readerJob = scope.launch(Dispatchers.IO) {
            try {
                val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
                while (isActive) {
                    val line = reader.readLine() ?: break
                    val packet = NetworkPacket.fromJson(line) ?: continue
                    onPacketReceived(packet)
                }
                onDisconnected(null)
            } catch (e: Exception) {
                if (isActive) {
                    Log.e("LanLink", "Reader error: ${e.message}")
                    onDisconnected(e.message)
                }
            } finally {
                close()
            }
        }
    }

    /** Sends any NetworkPacket to the connected Linux PC over TLS. */
    suspend fun sendPacket(packet: NetworkPacket): Boolean = withContext(Dispatchers.IO) {
        try {
            val out = writer ?: return@withContext false
            synchronized(out) {
                out.write(packet.toJsonLine())
                out.flush()
            }
            true
        } catch (e: Exception) {
            Log.e("LanLink", "Send error: ${e.message}")
            false
        }
    }

    /** Sends a pairing request (`pair: true`) to the Linux PC. */
    suspend fun requestPair(): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_PAIR,
                body = JSONObject().put("pair", true)
            )
        )
    }

    /** Sends an unpair notification (`pair: false`) to the Linux PC. */
    suspend fun unpair(): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_PAIR,
                body = JSONObject().put("pair", false)
            )
        )
    }

    /** Sends a Ping packet to trigger a desktop notification on Linux. */
    suspend fun sendPing(message: String = "Ping from Linroid!"): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_PING,
                body = JSONObject().put("message", message)
            )
        )
    }

    /** Requests the current battery charge and charging state from the Linux PC. */
    suspend fun requestBattery(): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_BATTERY_REQUEST,
                body = JSONObject().put("request", true)
            )
        )
    }

    /** Sends clipboard text to the Linux PC. */
    suspend fun sendClipboard(content: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_CLIPBOARD,
                body = JSONObject().put("content", content)
            )
        )
    }

    /** Shares a URL to open in the Linux PC's browser. */
    suspend fun sendUrl(url: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_SHARE_REQUEST,
                body = JSONObject().put("url", url)
            )
        )
    }

    /** Shares plain text to the Linux PC. */
    suspend fun sendText(text: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_SHARE_REQUEST,
                body = JSONObject().put("text", text)
            )
        )
    }

    /** Requests the list of active MPRIS media players on Linux. */
    suspend fun requestMprisPlayers(): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MPRIS_REQUEST,
                body = JSONObject().put("requestPlayerList", true)
            )
        )
    }

    /** Requests current track info and volume for [player]. */
    suspend fun requestMprisStatus(player: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MPRIS_REQUEST,
                body = JSONObject().apply {
                    put("player", player)
                    put("requestNowPlaying", true)
                    put("requestVolume", true)
                }
            )
        )
    }

    /** Sends an MPRIS playback action ("PlayPause", "Next", "Previous", "Stop"). */
    suspend fun sendMprisAction(player: String, action: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MPRIS_REQUEST,
                body = JSONObject().apply {
                    put("player", player)
                    put("action", action)
                }
            )
        )
    }

    /** Sets the MPRIS player volume (0..100). */
    suspend fun setMprisVolume(player: String, volume: Int): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MPRIS_REQUEST,
                body = JSONObject().apply {
                    put("player", player)
                    put("setVolume", volume.coerceIn(0, 100))
                }
            )
        )
    }

    /** Requests the list of audio output sinks and their system volumes from Linux. */
    suspend fun requestSystemVolumeSinks(): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_SYSTEMVOLUME_REQUEST,
                body = JSONObject().put("requestSinks", true)
            )
        )
    }

    /** Sets the Linux system master volume for [sinkName] (0..maxVolume). */
    suspend fun setSystemVolume(sinkName: String, rawVolume: Int): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_SYSTEMVOLUME_REQUEST,
                body = JSONObject().apply {
                    put("name", sinkName)
                    put("volume", rawVolume.coerceAtLeast(0))
                }
            )
        )
    }

    /** Requests album art bytes for [albumArtUrl] from the Linux PC. */
    suspend fun requestAlbumArt(player: String, albumArtUrl: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MPRIS_REQUEST,
                body = JSONObject().apply {
                    put("player", player)
                    put("albumArtUrl", albumArtUrl)
                }
            )
        )
    }

    /** Downloads a binary payload (e.g. album art) from Linux over a TLS payload socket. */
    suspend fun receivePayload(port: Int, payloadSize: Long): ByteArray? = withContext(Dispatchers.IO) {
        if (payloadSize <= 0L || payloadSize > 20L * 1024 * 1024) return@withContext null
        try {
            val sslContext = CertificationManager.createSslContext(
                context = context,
                expectedPeerCert = expectedPeerCert
            )
            val socket = (sslContext.socketFactory.createSocket() as SSLSocket).apply {
                connect(InetSocketAddress(ipAddress, port), 5000)
                useClientMode = true
                startHandshake()
            }
            socket.use { tls ->
                val buffer = ByteArray(payloadSize.toInt())
                DataInputStream(tls.inputStream).readFully(buffer)
                buffer
            }
        } catch (e: Exception) {
            Log.e("LanLink", "Payload download failed on port $port: ${e.message}")
            null
        }
    }

    /** Sends a file from Android [uri] to the Linux PC over a TLS payload server socket. */
    suspend fun sendFile(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var fileName = "shared_file"
            var fileSize = -1L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                    }
                }

            if (fileSize <= 0L) {
                fileSize = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }
            if (fileSize < 0L) return@withContext false

            val sslContext = CertificationManager.createSslContext(
                context = context,
                expectedPeerCert = expectedPeerCert
            )
            val serverSocket = (sslContext.serverSocketFactory.createServerSocket(0) as SSLServerSocket).apply {
                needClientAuth = true
                soTimeout = 15000
            }

            serverSocket.use { server ->
                val body = JSONObject().apply {
                    put("filename", fileName)
                    put("numberOfFiles", 1)
                    put("totalPayloadSize", fileSize)
                }
                val transferInfo = JSONObject().put("port", server.localPort)

                val sent = sendPacket(
                    NetworkPacket(
                        type = NetworkPacket.TYPE_SHARE_REQUEST,
                        body = body,
                        payloadSize = fileSize,
                        payloadTransferInfo = transferInfo
                    )
                )
                if (!sent) return@withContext false

                val client = server.accept() as SSLSocket
                client.use { tls ->
                    resolver.openInputStream(uri)?.use { input ->
                        val out = tls.outputStream
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                        }
                        out.flush()
                    } ?: return@withContext false
                }
            }
            true
        } catch (e: Exception) {
            Log.e("LanLink", "Send file failed: ${e.message}")
            false
        }
    }

    /** Sends relative mouse cursor movement to the Linux PC. */
    suspend fun sendMouseMove(dx: Float, dy: Float): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MOUSEPAD_REQUEST,
                body = JSONObject().apply {
                    put("dx", dx.toDouble())
                    put("dy", dy.toDouble())
                }
            )
        )
    }

    /** Sends a mouse click ("singleclick", "rightclick", "middleclick", "doubleclick"). */
    suspend fun sendMouseClick(clickType: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MOUSEPAD_REQUEST,
                body = JSONObject().put(clickType, true)
            )
        )
    }

    /** Sends vertical scroll delta to the Linux PC. */
    suspend fun sendMouseScroll(dy: Float): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MOUSEPAD_REQUEST,
                body = JSONObject().apply {
                    put("scroll", true)
                    put("dx", 0.0)
                    put("dy", dy.toDouble())
                }
            )
        )
    }

    /** Sends typed text/characters to the Linux PC. */
    suspend fun sendKey(text: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MOUSEPAD_REQUEST,
                body = JSONObject().put("key", text)
            )
        )
    }

    /** Sends a KDE Connect specialKey code (e.g. 1=Backspace, 12=Enter, 20=Esc). */
    suspend fun sendSpecialKey(specialKey: Int): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_MOUSEPAD_REQUEST,
                body = JSONObject().put("specialKey", specialKey)
            )
        )
    }

    /** Requests the list of configured shell commands from the Linux PC. */
    suspend fun requestRunCommands(): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_RUNCOMMAND_REQUEST,
                body = JSONObject().put("requestCommandList", true)
            )
        )
    }

    /** Executes the remote Linux shell command identified by [key]. */
    suspend fun executeRunCommand(key: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_RUNCOMMAND_REQUEST,
                body = JSONObject().put("key", key)
            )
        )
    }

    /** Closes the TLS socket and cancels the background reader job. */
    fun close() {
        readerJob?.cancel()
        readerJob = null
        try {
            sslSocket?.close()
        } catch (_: Exception) {
        }
        sslSocket = null
        writer = null
    }

    /** Attaches an already-upgraded incoming TLS socket (used when Linux connects to phone). */
    fun attachIncoming(scope: CoroutineScope, tlsSocket: SSLSocket) {
        sslSocket = tlsSocket
        writer = BufferedWriter(OutputStreamWriter(tlsSocket.getOutputStream(), Charsets.UTF_8))
        startReader(scope, tlsSocket)
    }

    /** Mirrors an Android notification (with optional PNG app icon payload) to the Linux desktop. */
    suspend fun sendNotification(
        id: String,
        appName: String,
        title: String,
        text: String,
        isClearable: Boolean = true,
        timeMillis: Long = System.currentTimeMillis(),
        iconPng: ByteArray? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val ticker = if (title.isNotBlank() && text.isNotBlank()) {
            "$title: $text"
        } else {
            title.ifBlank { text }
        }

        val body = JSONObject().apply {
            put("id", id)
            put("appName", appName)
            put("title", title)
            put("text", text)
            put("ticker", ticker)
            put("isClearable", isClearable)
            put("time", timeMillis.toString())
        }

        if (iconPng == null || iconPng.isEmpty()) {
            return@withContext sendPacket(
                NetworkPacket(type = NetworkPacket.TYPE_NOTIFICATION, body = body)
            )
        }

        return@withContext try {
            val md5 = java.security.MessageDigest.getInstance("MD5")
                .digest(iconPng)
                .joinToString("") { "%02x".format(it) }
            body.put("payloadHash", md5)

            val sslContext = CertificationManager.createSslContext(
                context = context,
                expectedPeerCert = expectedPeerCert
            )
            val serverSocket = openPayloadServerSocket(sslContext).apply {
                needClientAuth = true
                soTimeout = 4000
            }

            serverSocket.use { server ->
                Log.d("LanLink", "Sending notif icon (${iconPng.size}B) on port ${server.localPort}")
                val sent = sendPacket(
                    NetworkPacket(
                        type = NetworkPacket.TYPE_NOTIFICATION,
                        body = body,
                        payloadSize = iconPng.size.toLong(),
                        payloadTransferInfo = JSONObject().put("port", server.localPort)
                    )
                )
                if (!sent) return@withContext false

                try {
                    val client = server.accept() as SSLSocket
                    client.use { tls ->
                        tls.outputStream.write(iconPng)
                        tls.outputStream.flush()
                    }
                    Log.d("LanLink", "Linux downloaded notif icon successfully")
                } catch (e: Exception) {
                    Log.d("LanLink", "Notif icon download skipped/timed out: ${e.message}")
                }
            }
            true
        } catch (e: Exception) {
            Log.e("LanLink", "Notification icon send error: ${e.message}")
            sendPacket(NetworkPacket(type = NetworkPacket.TYPE_NOTIFICATION, body = body))
        }
    }

    // tell the kde connect to this notification was dismissed on android
    suspend fun cancelNotification(id: String): Boolean {
        return sendPacket(
            NetworkPacket(
                type = NetworkPacket.TYPE_NOTIFICATION,
                body = JSONObject().apply {
                    put("id", id)
                    put("isCancel", true)
                }
            )
        )
    }

    companion object {
        private fun openPayloadServerSocket(sslContext: javax.net.ssl.SSLContext): SSLServerSocket {
            for (port in 1739..1764) {
                try {
                    return sslContext.serverSocketFactory.createServerSocket(port) as SSLServerSocket
                } catch (_: Exception) {
                }
            }
            return sslContext.serverSocketFactory.createServerSocket(0) as SSLServerSocket
        }

        /**
         * Completes the KDE Connect handshake for an incoming TCP connection from Linux:
         * reads Linux's identity packet, upgrades to TLS (phone acts as TLS client), and returns a live LanLink.
         */
        suspend fun acceptIncoming(
            context: Context,
            plainSocket: Socket,
            scope: CoroutineScope,
            expectedPeerCertProvider: (String) -> ByteArray?,
            onPeerCert: (String, ByteArray) -> Unit,
            onDeviceDiscovered: (Device) -> Unit = {},
            onPacketReceived: (String, String, NetworkPacket) -> Unit,
            onDisconnected: (String) -> Unit
        ): Pair<String, LanLink>? = withContext(Dispatchers.IO) {
            try {
                // Read identity line byte-by-byte without BufferedReader so TLS bytes aren't buffered ahead
                val identityLine = readLineUnbuffered(plainSocket.getInputStream()) ?: return@withContext null
                val identityPacket = NetworkPacket.fromJson(identityLine) ?: return@withContext null
                if (identityPacket.type != NetworkPacket.TYPE_IDENTITY) return@withContext null

                val deviceId = identityPacket.body.optString("deviceId", "")
                val deviceName = identityPacket.body.optString("deviceName", "Linux")
                val rawType = identityPacket.body.optString("deviceType", "laptop")
                val deviceType = if (rawType.equals("laptop", ignoreCase = true)) {
                    DeviceType.LAPTOP
                } else {
                    DeviceType.DESKTOP
                }
                val ip = plainSocket.inetAddress?.hostAddress ?: return@withContext null
                if (deviceId.isBlank()) return@withContext null

                onDeviceDiscovered(
                    Device(
                        id = deviceId,
                        name = deviceName,
                        deviceType = deviceType,
                        ipAddress = ip,
                        isReachable = true
                    )
                )

                val expectedCert = expectedPeerCertProvider(deviceId)
                val sslContext = CertificationManager.createSslContext(
                    context = context,
                    expectedPeerCert = expectedCert,
                    onPeerCert = { cert -> onPeerCert(deviceId, cert) }
                )

                val tlsSocket = (sslContext.socketFactory.createSocket(
                    plainSocket,
                    ip,
                    plainSocket.port,
                    true
                ) as SSLSocket).apply {
                    useClientMode = true
                    startHandshake()
                }

                val link = LanLink(
                    context = context,
                    deviceId = deviceId,
                    ipAddress = ip,
                    expectedPeerCert = expectedCert,
                    onPeerCert = { cert -> onPeerCert(deviceId, cert) },
                    onPacketReceived = { packet -> onPacketReceived(deviceId, deviceName, packet) },
                    onDisconnected = { onDisconnected(deviceId) }
                )
                link.attachIncoming(scope, tlsSocket)
                deviceId to link
            } catch (e: Exception) {
                Log.e("LanLink", "Accept incoming failed: ${e.message}")
                try {
                    plainSocket.close()
                } catch (_: Exception) {
                }
                null
            }
        }

        private fun readLineUnbuffered(input: java.io.InputStream): String? {
            val bytes = java.io.ByteArrayOutputStream()
            while (true) {
                val b = input.read()
                if (b == -1) return if (bytes.size() == 0) null else bytes.toString(Charsets.UTF_8.name())
                if (b == '\n'.code) break
                bytes.write(b)
            }
            return bytes.toString(Charsets.UTF_8.name())
        }
    }
}
