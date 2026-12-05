package com.uvindu.linroid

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.model.DistroTypes
import com.uvindu.linroid.ui.features.ConnectionUI
import com.uvindu.linroid.ui.features.HomeUi
import com.uvindu.linroid.ui.features.PermissionsUi
import com.uvindu.linroid.ui.features.WelcomeUi
import com.uvindu.linroid.ui.theme.LinroidTheme
import com.uvindu.linroid.ui.viewModel.LinroidViewModel

private enum class OnboardingStep {
    WELCOME,
    PERMISSIONS,
    CONNECTION,
    HOME
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LinroidTheme {
                val viewModel: LinroidViewModel = viewModel()
                val devices by viewModel.devices.collectAsState()
                var step by remember { mutableStateOf(OnboardingStep.WELCOME) }

                var selectedDevice by remember { mutableStateOf<Device?>(null) }

                BackHandler(enabled = step != OnboardingStep.WELCOME && step != OnboardingStep.HOME) {
                    step = when (step) {
                        OnboardingStep.CONNECTION -> OnboardingStep.PERMISSIONS
                        OnboardingStep.PERMISSIONS -> OnboardingStep.WELCOME
                        OnboardingStep.WELCOME, OnboardingStep.HOME -> OnboardingStep.WELCOME
                    }
                }

                // Material 3 shared-axis horizontal transition between onboarding steps
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        val animSpec = tween<Float>(durationMillis = 350, easing = FastOutSlowInEasing)
                        val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(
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
                            onPairDevice = { viewModel.pairDevice(it) },
                            onContinue = { device ->
                                selectedDevice = device.copy(linuxDistro = DistroTypes.Omarchy)
                                step = OnboardingStep.HOME
                            }
                        )
                        OnboardingStep.HOME -> {
                            val active = devices.find { it.id == selectedDevice?.id }
                                ?.copy(linuxDistro = DistroTypes.Omarchy)
                                ?: selectedDevice
                            if (active != null) {
                                HomeUi(
                                    device = active,
                                    onRefresh = { viewModel.refresh() },
                                    onPing = { viewModel.pingDevice(active) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
