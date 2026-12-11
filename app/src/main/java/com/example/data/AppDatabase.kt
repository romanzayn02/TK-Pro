package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CustomerEntity::class, TransactionEntity::class],
    version = 5,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun ledgerDao(): LedgerDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private fun hasColumn(db: SupportSQLiteDatabase, tableName: String, columnName: String): Boolean {
            db.query("PRAGMA table_info($tableName)").use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0 && cursor.getString(nameIdx) == columnName) {
                        return true
                    }
                }
            }
            return false
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "customers", "partyType")) {
                    db.execSQL("ALTER TABLE customers ADD COLUMN partyType TEXT NOT NULL DEFAULT 'CUSTOMER'")
                }
                if (!hasColumn(db, "customers", "address")) {
                    db.execSQL("ALTER TABLE customers ADD COLUMN address TEXT NOT NULL DEFAULT ''")
                }
                if (!hasColumn(db, "customers", "avatarColorHex")) {
                    db.execSQL("ALTER TABLE customers ADD COLUMN avatarColorHex INTEGER NOT NULL DEFAULT 4278227434")
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "customers", "photoUri")) {
                    db.execSQL("ALTER TABLE customers ADD COLUMN photoUri TEXT")
                }
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "customers", "uuid")) {
                    db.execSQL("ALTER TABLE customers ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
                }
                if (!hasColumn(db, "transactions", "uuid")) {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
                }
                if (!hasColumn(db, "transactions", "updatedAt")) {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("UPDATE transactions SET updatedAt = timestamp WHERE updatedAt = 0")
                }
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "customers", "sharedLedgerId")) {
                    db.execSQL("ALTER TABLE customers ADD COLUMN sharedLedgerId TEXT")
                }
                if (!hasColumn(db, "customers", "sharedInviteCode")) {
                    db.execSQL("ALTER TABLE customers ADD COLUMN sharedInviteCode TEXT")
                }
                if (!hasColumn(db, "customers", "sharedViewToken")) {
                    db.execSQL("ALTER TABLE customers ADD COLUMN sharedViewToken TEXT")
                }
                if (!hasColumn(db, "customers", "sharedLinkStatus")) {
                    db.execSQL("ALTER TABLE customers ADD COLUMN sharedLinkStatus TEXT NOT NULL DEFAULT 'LOCAL'")
                }
                if (!hasColumn(db, "transactions", "syncStatus")) {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'LOCAL'")
                }
                if (!hasColumn(db, "transactions", "addedByRemote")) {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN addedByRemote INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tallykhata_pro_ledger.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
