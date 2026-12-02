package com.vybe.player.di

import android.content.Context
import androidx.room.Room
import com.vybe.player.data.db.LibraryDao
import com.vybe.player.data.db.MediaDao
import com.vybe.player.data.db.PlaybackStateDao
import com.vybe.player.data.db.PlaylistDao
import com.vybe.player.data.db.VybeDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): VybeDatabase =
        Room.databaseBuilder(context, VybeDatabase::class.java, "vybe.db")
            // No fallbackToDestructiveMigration anywhere: losing a user's watch history
            // because of a version bump is a data-loss bug, not a convenience.
            .build()

    @Provides fun mediaDao(db: VybeDatabase): MediaDao = db.mediaDao()
    @Provides fun playbackStateDao(db: VybeDatabase): PlaybackStateDao = db.playbackStateDao()
    @Provides fun playlistDao(db: VybeDatabase): PlaylistDao = db.playlistDao()
    @Provides fun libraryDao(db: VybeDatabase): LibraryDao = db.libraryDao()

    @Provides
    @Singleton
    @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    /**
     * Room schema export destination required by `exportSchema = true`.
     * Committed to app/schemas so migrations are reviewable.
     */
    @Suppress("unused")
    private const val SCHEMA_LOCATION = "app/schemas"
}

