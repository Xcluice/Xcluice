package com.xcluice.app

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.SvgDecoder

class XApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        com.xcluice.app.state.App.init(this)
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient(com.xcluice.app.data.Api.http)
            .components {
                if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory())
                else add(GifDecoder.Factory())
                add(SvgDecoder.Factory())
                add(com.xcluice.app.data.SbResizeInterceptor())
            }
            .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizePercent(0.25).build() }
            .diskCache { coil.disk.DiskCache.Builder().directory(cacheDir.resolve("img")).maxSizeBytes(500L * 1024 * 1024).build() }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(120)
            .build()
}
