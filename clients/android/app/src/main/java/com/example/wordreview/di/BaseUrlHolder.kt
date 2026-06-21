package com.example.wordreview.di

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrl
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the current server base URL so the OkHttp interceptor can rewrite
 * requests without rebuilding Retrofit when the user changes endpoint in
 * Settings. Defaults to the emulator loopback; the SettingsViewModel pushes
 * the persisted value into here on app start.
 */
@Singleton
class BaseUrlHolder @Inject constructor() {
    private val _url = MutableStateFlow(DEFAULT)

    val current: StateFlow<String> = _url.asStateFlow()

    fun set(value: String) {
        val normalized = value.trim().removeSuffix("/")
        if (normalized.isEmpty()) return
        if (normalized == _url.value) return
        runCatching { normalized.toHttpUrl() }
            .onSuccess { _url.value = normalized }
    }

    fun parsed(): okhttp3.HttpUrl = _url.value.toHttpUrl()

    companion object {
        const val DEFAULT = "http://10.0.2.2:8765"
    }
}
