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

// Incrementa versión a 7 para agregar la columna postId en notificaciones sin perder datos
@Database(entities = [NotificacionEntity::class, DraftEntity::class, PendingPostEntity::class], version = 8, exportSchema = false)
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

        // Migración 6 -> 7: agrega postId nullable a notificaciones para navegar al anuncio al pulsarla
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notificaciones` ADD COLUMN `postId` INTEGER")
            }
        }

        // Migración 7 -> 8: "permitir comentarios" al crear un anuncio (borradores y buzón de salida)
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `drafts` ADD COLUMN `allowComments` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `pending_posts` ADD COLUMN `allowComments` INTEGER NOT NULL DEFAULT 1")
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
                    // Aplica migraciones 5->6 (buzón) y 6->7 (postId en notificaciones) conservando datos previos
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
