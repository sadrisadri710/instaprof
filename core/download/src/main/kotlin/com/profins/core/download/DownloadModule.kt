package com.profins.core.download

import com.profins.core.domain.repository.BackgroundSyncScheduler
import com.profins.core.domain.repository.DownloadRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DownloadModule {
    @Binds abstract fun bindRepository(impl: DownloadRepositoryImpl): DownloadRepository

    @Binds abstract fun bindSaver(impl: MediaStoreSaver): MediaSaver

    @Binds abstract fun bindScheduler(impl: WorkManagerDownloadScheduler): DownloadScheduler

    @Binds abstract fun bindBackgroundSync(impl: WorkManagerBackgroundSyncScheduler): BackgroundSyncScheduler

    @Binds abstract fun bindReader(impl: ContentResolverReader): SharedContentReader
}
