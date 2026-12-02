package com.notch.nplayer.di

import android.content.Context
import com.notch.nplayer.data.local.FolderDao
import com.notch.nplayer.data.local.NPlayerDatabase
import com.notch.nplayer.data.local.PlaylistDao
import com.notch.nplayer.data.local.SongDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): NPlayerDatabase =
        NPlayerDatabase.build(context)

    @Provides
    fun provideSongDao(db: NPlayerDatabase): SongDao = db.songDao()

    @Provides
    fun providePlaylistDao(db: NPlayerDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideFolderDao(db: NPlayerDatabase): FolderDao = db.folderDao()
}
