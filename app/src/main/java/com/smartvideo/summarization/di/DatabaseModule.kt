package com.smartvideo.summarization.di

import com.smartvideo.summarization.database.ObjectBox
import com.smartvideo.summarization.database.entity.FrameEntity
import com.smartvideo.summarization.database.entity.PersonEntity
import com.smartvideo.summarization.database.entity.SummaryEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.objectbox.Box
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides @Singleton
    fun providePersonBox(): Box<PersonEntity> = ObjectBox.boxStore.boxFor(PersonEntity::class.java)

    @Provides @Singleton
    fun provideFrameBox(): Box<FrameEntity> = ObjectBox.boxStore.boxFor(FrameEntity::class.java)

    @Provides @Singleton
    fun provideSummaryBox(): Box<SummaryEntity> = ObjectBox.boxStore.boxFor(SummaryEntity::class.java)
}
