package com.ghostcam.rec.di

import com.ghostcam.rec.data.AiSummaryRepository
import com.ghostcam.rec.data.PlaceholderAiSummaryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindAiSummaryRepository(
        impl: PlaceholderAiSummaryRepository
    ): AiSummaryRepository
}
