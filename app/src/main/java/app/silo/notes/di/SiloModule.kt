package app.silo.notes.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import app.silo.notes.data.dao.SiloDao
import app.silo.notes.data.database.SiloDatabase
import app.silo.notes.data.local.SiloPreferencesRepository
import app.silo.notes.data.repositories.SiloNotesRepository
import app.silo.notes.domain.repository.NotesRepository
import app.silo.notes.domain.repository.PreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SiloDataModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SiloDatabase =
        Room.databaseBuilder(
            context,
            SiloDatabase::class.java,
            SiloDatabase.DATABASE_NAME
        )
            .addMigrations(*SiloDatabase.ALL_MIGRATIONS)
            .build()

    @Provides
    fun provideSiloDao(database: SiloDatabase): SiloDao = database.siloDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile("silo_preferences") }
        )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SiloRepositoryBindingsModule {

    @Binds
    @Singleton
    abstract fun bindNotesRepository(impl: SiloNotesRepository): NotesRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: SiloPreferencesRepository): PreferencesRepository
}
