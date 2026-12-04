package com.uvindu.linroid.ui.viewModel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.uvindu.linroid.model.Device
import com.uvindu.linroid.network.LanDiscovery
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LinroidViewModel(application: Application) : AndroidViewModel(application) {
    private val discovery = LanDiscovery(application)

    private val _devices = MutableStateFlow<List<Device>>(emptyList())
    val devices: StateFlow<List<Device>> = _devices.asStateFlow()

    init {
        discovery.start(viewModelScope)
        discovery.broadcastIdentity(viewModelScope)

        viewModelScope.launch {
            discovery.discoveredDevices.collect {
                deviceMap ->
                    _devices.value = deviceMap.values.toList()
            }
        }
    }

    fun refresh() {
        discovery.broadcastIdentity(viewModelScope)
    }

    override fun onCleared() {
        super.onCleared()
        discovery.stop()
    }
}