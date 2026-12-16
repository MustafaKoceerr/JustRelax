package com.mustafakoceerr.justrelax.core.data.di

import com.mustafakoceerr.justrelax.core.data.download.SoundDownloader
import com.mustafakoceerr.justrelax.core.data.freesound.FreesoundRepository
import com.mustafakoceerr.justrelax.core.data.freesound.NetworkFreesoundRepository
import com.mustafakoceerr.justrelax.core.data.freesound.preferredFreesoundPreviews
import com.mustafakoceerr.justrelax.core.data.repository.AiMixRepository
import com.mustafakoceerr.justrelax.core.data.repository.AiMixRepositoryImpl
import com.mustafakoceerr.justrelax.core.data.repository.AppSetupRepository
import com.mustafakoceerr.justrelax.core.data.repository.ConsentRepository
import com.mustafakoceerr.justrelax.core.data.repository.DataStoreConsentRepository
import com.mustafakoceerr.justrelax.core.data.repository.AppSetupRepositoryImpl
import com.mustafakoceerr.justrelax.core.data.repository.DatabaseSavedSceneRepository
import com.mustafakoceerr.justrelax.core.data.repository.LegalRepository
import com.mustafakoceerr.justrelax.core.data.repository.LegalRepositoryImpl
import com.mustafakoceerr.justrelax.core.data.repository.OfflineFirstSoundRepository
import com.mustafakoceerr.justrelax.core.data.repository.DataStoreLastSceneStore
import com.mustafakoceerr.justrelax.core.data.repository.InMemorySceneRepository
import com.mustafakoceerr.justrelax.core.data.repository.LastSceneStore
import com.mustafakoceerr.justrelax.core.data.repository.SceneKeeper
import com.mustafakoceerr.justrelax.core.data.repository.SavedSceneRepository
import com.mustafakoceerr.justrelax.core.data.repository.SceneRepository
import com.mustafakoceerr.justrelax.core.data.repository.SoundRepository
import com.mustafakoceerr.justrelax.core.data.repository.StarterPackInstaller
import com.mustafakoceerr.justrelax.core.data.repository.DatabaseUserSoundRepository
import com.mustafakoceerr.justrelax.core.data.repository.UserSoundRepository
import com.mustafakoceerr.justrelax.core.common.dispatcher.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import com.mustafakoceerr.justrelax.core.data.repository.UserPreferencesRepository
import com.mustafakoceerr.justrelax.core.data.repository.UserPreferencesRepositoryImpl
import com.mustafakoceerr.justrelax.core.data.sync.DataStoreSyncTimestampStore
import com.mustafakoceerr.justrelax.core.data.sync.DatabaseSoundCatalogSync
import com.mustafakoceerr.justrelax.core.data.sync.SoundCatalogSync
import com.mustafakoceerr.justrelax.core.data.sync.SyncTimestampStore
import com.mustafakoceerr.justrelax.core.data.DataConstants
import com.mustafakoceerr.justrelax.core.data.DataStoreInstallIdProvider
import com.mustafakoceerr.justrelax.core.network.api.InstallIdProvider
import okio.FileSystem
import org.koin.core.qualifier.named
import okio.SYSTEM
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
val dataModule = module {
    includes(platformDataModule)

    single<Clock> { Clock.System }
    single<FileSystem> { FileSystem.SYSTEM }

    // Internal sources behind SoundRepository
    singleOf(::DatabaseSoundCatalogSync) { bind<SoundCatalogSync>() }
    single<SyncTimestampStore> { DataStoreSyncTimestampStore(get(named(DataConstants.STATE)), get()) }
    singleOf(::SoundDownloader)

    singleOf(::OfflineFirstSoundRepository) { bind<SoundRepository>() }
    singleOf(::DatabaseSavedSceneRepository) { bind<SavedSceneRepository>() }
    single<UserPreferencesRepository> { UserPreferencesRepositoryImpl(get(named(DataConstants.SETTINGS)), get(), get()) }
    single<ConsentRepository> { DataStoreConsentRepository(get(named(DataConstants.SETTINGS)), get(), get(), get()) }
    single<AppSetupRepository> { AppSetupRepositoryImpl(get(named(DataConstants.STATE)), get()) }
    singleOf(::LegalRepositoryImpl) { bind<LegalRepository>() }
    singleOf(::AiMixRepositoryImpl) { bind<AiMixRepository>() }
    singleOf(::InMemorySceneRepository)
    single<SceneRepository> { get<InMemorySceneRepository>() }
    single<LastSceneStore> { DataStoreLastSceneStore(get(named(DataConstants.STATE)), get()) }
    single<InstallIdProvider> { DataStoreInstallIdProvider(get(named(DataConstants.STATE)), newId = { Uuid.random().toString() }) }
    single<FreesoundRepository> { NetworkFreesoundRepository(get(), get(), get(), preferredFreesoundPreviews) }
    single<UserSoundRepository> {
        DatabaseUserSoundRepository(get(), get(), get(), get(), get(), newId = { "user-${Uuid.random()}" })
    }
    single { StarterPackInstaller(get(), get(), CoroutineScope(SupervisorJob() + get<DispatcherProvider>().io)) }
    // Brings back the last scene (paused) at start and keeps saving it.
    single(createdAtStart = true) {
        SceneKeeper(get(), get(), get(), get(), CoroutineScope(SupervisorJob() + get<DispatcherProvider>().io)).also { it.start() }
    }
}
