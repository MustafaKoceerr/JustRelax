package com.mustafakoceerr.justrelax.di

import com.mustafakoceerr.justrelax.core.network.api.IntegrityTokenProvider
import com.mustafakoceerr.justrelax.core.network.source.SoundRemoteDataSource
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/** Debug builds read the same bundled sound pack as release builds and skip Play Integrity. */
val buildTypeModule = module {
    single<SoundRemoteDataSource> { AssetSoundCatalog(androidContext()) }
    // The local API proxy runs with INTEGRITY_REQUIRED=false; a debug build is never Play-recognized anyway.
    single<IntegrityTokenProvider> { IntegrityTokenProvider { "debug" } }
}
