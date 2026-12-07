package com.uvindu.linroid.ui.viewModel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DistroTypes
import com.uvindu.linroid.model.MprisState
import com.uvindu.linroid.model.ReceivedFile
import com.uvindu.linroid.model.RunCommand
import com.uvindu.linroid.network.ConnectionManager
import com.uvindu.linroid.service.LinroidService
import kotlinx.coroutines.flow.StateFlow

class LinroidViewModel(application: Application) : AndroidViewModel(application) {
    private val manager = ConnectionManager.getInstance(application)

    val isDatabaseLoaded: StateFlow<Boolean> = manager.isDatabaseLoaded
    val savedDevice: StateFlow<Device?> = manager.savedDevice
    val devices: StateFlow<List<Device>> = manager.devices
    val statusMessage: StateFlow<String?> = manager.statusMessage
    val remoteClipboard: StateFlow<String?> = manager.remoteClipboard
    val mprisState: StateFlow<MprisState> = manager.mprisState
    val runCommands: StateFlow<List<RunCommand>> = manager.runCommands
    val dynamicColorEnabled: StateFlow<Boolean> = manager.dynamicColorEnabled
    val ringingFromDevice: StateFlow<String?> = manager.ringingFromDevice
    val receivedFile: StateFlow<ReceivedFile?> = manager.receivedFile
    val tailscaleIp: StateFlow<String?> = manager.tailscaleIp

    val phoneName: String = manager.phoneName
    val phoneId: String = manager.phoneId

    init {
        ContextCompat.startForegroundService(
            application,
            Intent(application, LinroidService::class.java)
        )
        manager.start()
    }

    fun refresh() = manager.refresh()
    fun clearStatus() = manager.clearStatus()
    fun stopRinging() = manager.stopRinging()
    fun clearReceivedFile() = manager.clearReceivedFile()
    fun handleNotificationIntent(intent: Intent?) = manager.handleNotificationIntent(intent)
    fun savePairedDevice(device: Device, distro: DistroTypes = DistroTypes.Omarchy) =
        manager.savePairedDevice(device, distro)
    fun setDynamicColor(enabled: Boolean) = manager.setDynamicColor(enabled)
    fun setTailscaleIp(ip: String) = manager.setTailscaleIp(ip)
    fun probeManualIp(ip: String) = manager.probeManualIp(ip)
    fun updateSavedDistro(distro: DistroTypes) = manager.updateSavedDistro(distro)
    fun pairDevice(device: Device) = manager.pairDevice(device)
    fun unpairDevice(device: Device) = manager.unpairDevice(device)
    fun pingDevice(device: Device) = manager.pingDevice(device)
    fun sendClipboard(device: Device, content: String) = manager.sendClipboard(device, content)
    fun sendTextOrUrl(device: Device, input: String) = manager.sendTextOrUrl(device, input)
    fun sendFile(device: Device, uri: Uri) = manager.sendFile(device, uri)
    fun sendMouseMove(device: Device, dx: Float, dy: Float) = manager.sendMouseMove(device, dx, dy)
    fun sendMouseClick(device: Device, clickType: String) = manager.sendMouseClick(device, clickType)
    fun sendMouseScroll(device: Device, dy: Float) = manager.sendMouseScroll(device, dy)
    fun sendRemoteKey(device: Device, text: String) = manager.sendRemoteKey(device, text)
    fun sendRemoteSpecialKey(device: Device, code: Int) = manager.sendRemoteSpecialKey(device, code)
    fun loadMprisPlayers(device: Device) = manager.loadMprisPlayers(device)
    fun selectMprisPlayer(device: Device, player: String) = manager.selectMprisPlayer(device, player)
    fun sendMprisAction(device: Device, action: String) = manager.sendMprisAction(device, action)
    fun setMprisVolume(device: Device, percent: Int) = manager.setMprisVolume(device, percent)
    fun loadRunCommands(device: Device) = manager.loadRunCommands(device)
    fun executeRunCommand(device: Device, command: RunCommand) = manager.executeRunCommand(device, command)
}
