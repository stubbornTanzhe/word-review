package com.example.wordreview.di

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DynamicBaseUrlInterceptor @Inject constructor(
    private val holder: BaseUrlHolder,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val target = holder.parsed()
        if (original.url.host == target.host && original.url.port == target.port) {
            return chain.proceed(original)
        }
        val newUrl: HttpUrl = original.url.newBuilder()
            .scheme(target.scheme)
            .host(target.host)
            .port(target.port)
            .build()
        return chain.proceed(original.newBuilder().url(newUrl).build())
    }
}
