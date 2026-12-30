package com.mystify.android

import android.app.Application
import com.mystify.android.core.RustBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MystifyApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _engineReady = MutableStateFlow(false)
    val engineReady: StateFlow<Boolean> = _engineReady.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        RustBridge.loadLibraryIfNeeded()
        appScope.launch {
            RustBridge.init(this@MystifyApp)
            _engineReady.value = true
        }
    }
}
