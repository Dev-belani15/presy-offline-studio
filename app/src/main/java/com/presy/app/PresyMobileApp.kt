package com.presy.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.presy.app.data.PresyArtworkLoader
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class PresyMobileApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = PresyArtworkLoader.createImageLoader(this)

    companion object {
        @Volatile
        var hasShownLaunchIntro: Boolean = false
    }
}
