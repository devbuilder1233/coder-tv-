package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.CategoryEntity
import com.example.data.model.ChannelEntity
import com.example.data.model.CountryEntity
import com.example.data.model.EpgProgramEntity
import com.example.data.model.FavoriteEntity
import com.example.data.model.RecentEntity
import com.example.data.model.StreamEntity

@Database(
    entities = [
        ChannelEntity::class,
        StreamEntity::class,
        EpgProgramEntity::class,
        CountryEntity::class,
        CategoryEntity::class,
        FavoriteEntity::class,
        RecentEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TvDatabase : RoomDatabase() {
    abstract fun tvDao(): TvDao

    companion object {
        @Volatile
        private var instance: TvDatabase? = null

        fun getInstance(context: Context): TvDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TvDatabase::class.java,
                    "worldcast_tv.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
