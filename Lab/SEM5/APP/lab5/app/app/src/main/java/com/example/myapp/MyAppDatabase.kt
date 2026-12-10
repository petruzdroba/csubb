package com.example.myapp

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.myapp.todo.data.Item
import com.example.myapp.todo.data.local.Converters
import com.example.myapp.todo.data.local.ItemDao

@Database(entities = [Item::class], version = 3)
@TypeConverters(Converters::class)
abstract class MyAppDatabase : RoomDatabase() {

    abstract fun itemDao(): ItemDao

    companion object {
        @Volatile
        private var INSTANCE: MyAppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("DROP TABLE IF EXISTS items")
                database.execSQL(
                    """
                    CREATE TABLE items (
                        _id TEXT NOT NULL,
                        name TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        date_opened INTEGER NOT NULL,
                        ammount REAL NOT NULL,
                        PRIMARY KEY(_id)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE items ADD COLUMN isPendingSync INTEGER NOT NULL DEFAULT 0"
                )
                database.execSQL(
                    "ALTER TABLE items ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0"
                )
                database.execSQL(
                    "ALTER TABLE items ADD COLUMN isNew INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getDatabase(context: Context): MyAppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context,
                    MyAppDatabase::class.java,
                    "app_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}
