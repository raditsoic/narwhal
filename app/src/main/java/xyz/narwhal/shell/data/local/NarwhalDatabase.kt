package xyz.narwhal.shell.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedRecordEntity::class,
        OutboxOpEntity::class,
        CachedWidgetEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class NarwhalDatabase : RoomDatabase() {
    abstract fun narwhalDao(): NarwhalDao

    companion object {
        @Volatile
        private var instance: NarwhalDatabase? = null

        fun getInstance(context: Context): NarwhalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NarwhalDatabase::class.java,
                    "narwhal_shell.db",
                ).build().also { instance = it }
            }
        }
    }
}
