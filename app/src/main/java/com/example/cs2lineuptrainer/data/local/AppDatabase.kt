package com.example.cs2lineuptrainer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// База данных приложения (SQLite через Room). version нужно увеличивать при каждом изменении таблиц
// и добавлять миграцию, иначе сохранённые данные пользователя не переживут обновление приложения.
// exportSchema = true: Room сохраняет схему каждой версии в app/schemas, по ним проверяются миграции.
@Database(
    entities = [LineupProgressEntity::class, CommunityLineupEntity::class, FavoriteEntity::class, ViewEventEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao
    abstract fun communityDao(): CommunityDao
    abstract fun interestDao(): InterestDao

    companion object {
        private const val NAME = "cs2_lineup_trainer.db"

        // Версия 1 -> 2: добавилась таблица событий для личной статистики. Прогресс, кэш и избранное при этом не трогаются:
        // пользователи, у которых уже стоит версия 1, обновляются без потери данных.
        // SQL должен в точности совпадать со схемой в app/schemas/.../2.json, иначе Room откажется открыть базу.
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `view_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`userId` TEXT NOT NULL, `mapId` TEXT NOT NULL, `grenade` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, `lineupId` TEXT NOT NULL, `at` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_view_events_userId_mapId` ON `view_events` (`userId`, `mapId`)")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
