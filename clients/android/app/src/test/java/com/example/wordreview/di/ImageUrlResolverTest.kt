package com.example.wordreview.di

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageUrlResolverTest {

    @Test
    fun resolvesRelativePathAgainstHolderBase() {
        val holder = BaseUrlHolder().apply { set("http://192.168.1.5:8765") }
        val resolver = ImageUrlResolver(holder)
        val url = resolver.resolve("data/page_images/abc.png")
        assertEquals(
            "http://192.168.1.5:8765/data/page_images/abc.png",
            url.toString(),
        )
    }

    @Test
    fun usesCurrentHolderValueWhenHolderChanges() {
        val holder = BaseUrlHolder().apply { set("http://1.2.3.4:80") }
        val resolver = ImageUrlResolver(holder)
        resolver.resolve("x") // first call
        holder.set("http://9.9.9.9:7000")
        val url = resolver.resolve("data/foo.png")
        assertEquals("http://9.9.9.9:7000/data/foo.png", url.toString())
    }

    @Test
    fun returnsNullForBlankOrNullPath() {
        val resolver = ImageUrlResolver(BaseUrlHolder())
        assertNull(resolver.resolve(null))
        assertNull(resolver.resolve(""))
        assertNull(resolver.resolve("   "))
    }
}
