package app.sideb.player

import android.app.Application
import app.sideb.player.data.AudioArtworkFetcher
import app.sideb.player.data.SideBNetwork
import app.sideb.player.data.TrackArtwork
import app.sideb.player.data.TrackArtworkKeyer
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File

class SideBApplication : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(SideBNetwork.imageClient)
            .components {
                add(TrackArtworkKeyer(), TrackArtwork::class.java)
                add(AudioArtworkFetcher.Factory(), TrackArtwork::class.java)
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "coil_image_cache"))
                    .maxSizeBytes(48L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
