package com.example.wordreview.di

import com.example.wordreview.data.local.SettingsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrl
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the current server base URL so the OkHttp interceptor can rewrite
 * requests without rebuilding Retrofit when the user changes endpoint in
 * Settings. Defaults to [SettingsDataStore.DEFAULT_BASE_URL] so the very
 * first API call (before DataStore has emitted) already targets the right
 * host instead of the stale emulator loopback.
 */
@Singleton
class BaseUrlHolder @Inject constructor() {
    private val _url = MutableStateFlow(SettingsDataStore.DEFAULT_BASE_URL)

    val current: StateFlow<String> = _url.asStateFlow()

    fun set(value: String) {
        val normalized = value.trim().removeSuffix("/")
        if (normalized.isEmpty()) return
        if (normalized == _url.value) return
        runCatching { normalized.toHttpUrl() }
            .onSuccess { _url.value = normalized }
    }

    fun parsed(): okhttp3.HttpUrl = _url.value.toHttpUrl()
}
