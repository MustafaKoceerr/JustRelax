package com.mustafakoceerr.justrelax.di

import android.content.Context
import com.mustafakoceerr.justrelax.core.network.dto.NetworkSound
import com.mustafakoceerr.justrelax.core.network.dto.NetworkSoundCatalog
import com.mustafakoceerr.justrelax.core.network.dto.withClipUrlsResolvedAgainst
import com.mustafakoceerr.justrelax.core.network.source.SoundRemoteDataSource
import kotlinx.serialization.json.Json

/**
 * The sound catalog that ships in the APK (androidApp/src/main/assets/sounds, written by
 * tools/sound-pipeline). Its clips are `asset:///` URLs, which the Android file downloader copies
 * out of the APK, so every built-in sound plays without a network.
 */
internal class AssetSoundCatalog(private val context: Context) : SoundRemoteDataSource {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getSounds(): List<NetworkSound> {
        val text = context.assets.open(CATALOG_PATH).bufferedReader().use { it.readText() }
        return json.decodeFromString<NetworkSoundCatalog>(text).sounds.withClipUrlsResolvedAgainst("asset:///$CATALOG_PATH")
    }

    private companion object {
        const val CATALOG_PATH = "sounds/sounds-v2.json"
    }
}
