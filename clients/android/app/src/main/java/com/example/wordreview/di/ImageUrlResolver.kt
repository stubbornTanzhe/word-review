package com.example.wordreview.di

import okhttp3.HttpUrl
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves a server-relative image path (e.g. "data/page_images/x.png") to a
 * fully-qualified URL using the current BaseUrlHolder value. Coil uses the
 * returned string as its model.
 */
@Singleton
class ImageUrlResolver @Inject constructor(
    private val holder: BaseUrlHolder,
) {
    fun resolve(path: String?): HttpUrl? {
        if (path.isNullOrBlank()) return null
        val base = holder.parsed()
        val relative = if (path.startsWith("/")) path else "/$path"
        return runCatching {
            base.newBuilder()
                .encodedPath(relative)
                .build()
        }.getOrNull()
    }
}
