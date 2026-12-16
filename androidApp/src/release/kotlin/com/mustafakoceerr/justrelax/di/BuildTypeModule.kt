package com.mustafakoceerr.justrelax.di

import com.mustafakoceerr.justrelax.core.network.source.SoundRemoteDataSource
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/** Release builds read the sound pack bundled in the APK instead of the CDN catalog. */
val buildTypeModule = module {
    single<SoundRemoteDataSource> { AssetSoundCatalog(androidContext()) }
}
