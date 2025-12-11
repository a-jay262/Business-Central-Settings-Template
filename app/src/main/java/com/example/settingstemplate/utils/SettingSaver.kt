package com.example.settingstemplate.utils

import android.content.Context
import androidx.room.Room
import com.example.settingstemplate.model.AppDatabase
import com.example.settingstemplate.model.SettingsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SettingSaver {

    private var db: AppDatabase? = null

    private fun getDb(context: Context): AppDatabase {
        if (db == null) {
            db = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "settings_db"
            ).fallbackToDestructiveMigration().build()
        }
        return db!!
    }

    suspend fun saveSettings(context: Context, settings: SettingsEntity) {
        withContext(Dispatchers.IO) {
            getDb(context).settingsDao().saveSettings(settings)
        }
    }

    suspend fun getSettings(context: Context): SettingsEntity? {
        return withContext(Dispatchers.IO) {
            getDb(context).settingsDao().getSettings()
        }
    }

    suspend fun deleteSettings(context: Context) {
        withContext(Dispatchers.IO) {
            getDb(context).settingsDao().deleteAll()
        }
    }
}
