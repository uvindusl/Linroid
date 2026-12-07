package com.uvindu.linroid

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uvindu.linroid.ui.components.sheets.FindPhoneSheet
import com.uvindu.linroid.ui.components.sheets.ReceivedFileSheet
import com.uvindu.linroid.ui.features.ConnectionUI
import com.uvindu.linroid.ui.features.HomeUi
import com.uvindu.linroid.ui.features.PermissionsUi
import com.uvindu.linroid.ui.features.WelcomeUi
import com.uvindu.linroid.ui.theme.LinroidTheme
import com.uvindu.linroid.ui.viewModel.LinroidViewModel

private enum class OnboardingStep {
    WELCOME,
    PERMISSIONS,
    CONNECTION
}

class MainActivity : ComponentActivity() {
    private val latestIntent = mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        latestIntent.value = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) latestIntent.value = intent
        enableEdgeToEdge()
        setContent {
            val viewModel: LinroidViewModel = viewModel()
            val pendingIntent = latestIntent.value
            androidx.compose.runtime.LaunchedEffect(pendingIntent) {
                if (pendingIntent != null) {
                    viewModel.handleNotificationIntent(pendingIntent)
                    latestIntent.value = null
                }
            }
            val dynamicColor by viewModel.dynamicColorEnabled.collectAsState()
            LinroidTheme(dynamicColor = dynamicColor) {
                val isDbLoaded by viewModel.isDatabaseLoaded.collectAsState()
                val savedDevice by viewModel.savedDevice.collectAsState()
                val devices by viewModel.devices.collectAsState()
                val remoteClipboard by viewModel.remoteClipboard.collectAsState()
                val mprisState by viewModel.mprisState.collectAsState()
                val runCommands by viewModel.runCommands.collectAsState()
                val ringingFrom by viewModel.ringingFromDevice.collectAsState()
                val receivedFile by viewModel.receivedFile.collectAsState()
                val tailscaleIp by viewModel.tailscaleIp.collectAsState()
                var step by remember { mutableStateOf(OnboardingStep.WELCOME) }

                when {
                    // Wait for Room's initial check so Welcome doesn't flash for paired users
                    !isDbLoaded -> Surface(modifier = Modifier.fillMaxSize()) {}

                    savedDevice != null -> {
                        val active = savedDevice!!
                        HomeUi(
                            device = active,
                            phoneName = viewModel.phoneName,
                            phoneId = viewModel.phoneId,
                            tailscaleIp = tailscaleIp,
                            dynamicColorEnabled = dynamicColor,
                            remoteClipboard = remoteClipboard,
                            mprisState = mprisState,
                            runCommands = runCommands,
                            onRefresh = { viewModel.refresh() },
                            onPing = { viewModel.pingDevice(active) },
                            onSendClipboard = { viewModel.sendClipboard(active, it) },
                            onSendTextOrUrl = { viewModel.sendTextOrUrl(active, it) },
                            onSendFile = { viewModel.sendFile(active, it) },
                            onMouseMove = { dx, dy -> viewModel.sendMouseMove(active, dx, dy) },
                            onMouseClick = { viewModel.sendMouseClick(active, it) },
                            onMouseScroll = { viewModel.sendMouseScroll(active, it) },
                            onSendRemoteText = { viewModel.sendRemoteKey(active, it) },
                            onSendSpecialKey = { viewModel.sendRemoteSpecialKey(active, it) },
                            onOpenMedia = { viewModel.loadMprisPlayers(active) },
                            onSelectMprisPlayer = { viewModel.selectMprisPlayer(active, it) },
                            onMprisAction = { viewModel.sendMprisAction(active, it) },
                            onMprisVolumeChange = { viewModel.setMprisVolume(active, it) },
                            onOpenCommands = { viewModel.loadRunCommands(active) },
                            onRunCommand = { viewModel.executeRunCommand(active, it) },
                            onDynamicColorChange = { viewModel.setDynamicColor(it) },
                            onTailscaleIpChange = { viewModel.setTailscaleIp(it) },
                            onDistroChange = { viewModel.updateSavedDistro(it) },
                            onUnpair = {
                                step = OnboardingStep.WELCOME
                                viewModel.unpairDevice(active)
                            },
                        )
                    }

                    else -> {
                        BackHandler(enabled = step != OnboardingStep.WELCOME) {
                            step = when (step) {
                                OnboardingStep.CONNECTION -> OnboardingStep.PERMISSIONS
                                OnboardingStep.PERMISSIONS -> OnboardingStep.WELCOME
                                OnboardingStep.WELCOME -> OnboardingStep.WELCOME
                            }
                        }

                        AnimatedContent(
                            targetState = step,
                            transitionSpec = {
                                val forward = targetState.ordinal > initialState.ordinal
                                val animSpec = tween<Float>(durationMillis = 350, easing = FastOutSlowInEasing)
                                val slideSpec = tween<IntOffset>(
                                    durationMillis = 350,
                                    easing = FastOutSlowInEasing
                                )
                                if (forward) {
                                    (slideInHorizontally(slideSpec) { it / 4 } + fadeIn(animSpec)) togetherWith
                                        (slideOutHorizontally(slideSpec) { -it / 4 } + fadeOut(animSpec))
                                } else {
                                    (slideInHorizontally(slideSpec) { -it / 4 } + fadeIn(animSpec)) togetherWith
                                        (slideOutHorizontally(slideSpec) { it / 4 } + fadeOut(animSpec))
                                }
                            },
                            label = "onboarding_transition"
                        ) { current ->
                            when (current) {
                                OnboardingStep.WELCOME -> WelcomeUi(
                                    onGetStarted = { step = OnboardingStep.PERMISSIONS }
                                )
                                OnboardingStep.PERMISSIONS -> PermissionsUi(
                                    onContinue = { step = OnboardingStep.CONNECTION }
                                )
                                OnboardingStep.CONNECTION -> ConnectionUI(
                                    devices = devices,
                                    onRefresh = { viewModel.refresh() },
                                    onProbeIp = { viewModel.probeManualIp(it) },
                                    onPairDevice = { viewModel.pairDevice(it) },
                                    onContinue = { device ->
                                        viewModel.savePairedDevice(device)
                                    }
                                )
                            }
                        }
                    }
                }

                ringingFrom?.let { deviceName ->
                    FindPhoneSheet(
                        deviceName = deviceName,
                        onFound = { viewModel.stopRinging() }
                    )
                }

                receivedFile?.let { file ->
                    ReceivedFileSheet(
                        file = file,
                        onDismiss = { viewModel.clearReceivedFile() }
                    )
                }
            }
        }
    }
}
