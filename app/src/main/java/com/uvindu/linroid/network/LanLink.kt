package com.uvindu.linroid.network

import android.content.Context
import android.util.Log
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
            plainSocket.connect(InetSocketAddress(ipAddress, tcpPort), 5000)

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
}
