package com.mystify.android

import android.app.Application
import com.mystify.android.core.BridgeResult
import com.mystify.android.core.RustBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EngineInitState {
    data object Loading : EngineInitState
    data object Ready : EngineInitState
    data class Failed(val message: String) : EngineInitState
}

class MystifyApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _engineState = MutableStateFlow<EngineInitState>(EngineInitState.Loading)
    val engineState: StateFlow<EngineInitState> = _engineState.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        RustBridge.loadLibraryIfNeeded()
        appScope.launch {
            _engineState.value = when (val res = RustBridge.init(this@MystifyApp)) {
                is BridgeResult.Success -> EngineInitState.Ready
                is BridgeResult.Failure -> EngineInitState.Failed(res.message)
            }
        }
    }
}
