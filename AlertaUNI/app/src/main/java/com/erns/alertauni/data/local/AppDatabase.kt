package com.erns.alertauni.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.erns.alertauni.data.model.DraftEntity
import com.erns.alertauni.data.model.NotificacionEntity
import com.erns.alertauni.data.model.PendingPostEntity

@Database(entities = [NotificacionEntity::class, DraftEntity::class, PendingPostEntity::class], version = 6, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun notificacionDao(): NotificacionDao
    abstract fun draftDao(): DraftDao
    abstract fun pendingPostDao(): PendingPostDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pending_posts` (`clientId` TEXT NOT NULL, `ownerKey` TEXT NOT NULL, " +
                        "`courseId` TEXT NOT NULL, `audience` TEXT NOT NULL, `receiverId` TEXT, `receiverName` TEXT, " +
                        "`priority` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `status` TEXT NOT NULL, " +
                        "`attempts` INTEGER NOT NULL, `serverPostId` INTEGER, `lastError` TEXT, `createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, `sentAt` INTEGER, PRIMARY KEY(`clientId`))"
                )
            }
        }

        @JvmStatic
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notificaciones-db"
                )
                    // 5 -> 6: agrega el buzon de salida sin tocar borradores ni notificaciones.
                    .addMigrations(MIGRATION_5_6)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
