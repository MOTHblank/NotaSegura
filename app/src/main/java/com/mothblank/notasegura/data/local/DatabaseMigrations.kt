package com.mothblank.notasegura.data.local

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.execSQL

object DatabaseMigrations {
    private val searchMigrationSql = listOf(
        "CREATE VIRTUAL TABLE IF NOT EXISTS purchase_search USING FTS4(productName TEXT NOT NULL, merchant TEXT, category TEXT NOT NULL, modelNumber TEXT, serialNumber TEXT, notes TEXT NOT NULL, tokenize=unicode61, content=`purchases`)",
        "CREATE VIRTUAL TABLE IF NOT EXISTS attachment_search USING FTS4(ocrText TEXT, tokenize=unicode61, content=`attachments`)",
        "INSERT INTO purchase_search(purchase_search) VALUES('rebuild')",
        "INSERT INTO attachment_search(attachment_search) VALUES('rebuild')"
    )

    // Room installs its external-content synchronization triggers after migration.
    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SQLiteConnection) {
            searchMigrationSql.forEach { db.execSQL(it) }
        }

        override fun migrate(db: SupportSQLiteDatabase) {
            searchMigrationSql.forEach { db.execSQL(it) }
        }
    }

    /**
     * Existing individual payments remain untouched. Plans are reconstructed
     * from their legacy series markers on first synchronization.
     */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SQLiteConnection) {
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS recurring_payment_plans (
                    id TEXT NOT NULL PRIMARY KEY,
                    title TEXT NOT NULL,
                    amountCents INTEGER NOT NULL,
                    startDate INTEGER NOT NULL,
                    anchorDay INTEGER NOT NULL,
                    isActive INTEGER NOT NULL
                )""".trimIndent()
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS recurring_payment_skips (
                    seriesId TEXT NOT NULL,
                    dueDate INTEGER NOT NULL,
                    PRIMARY KEY(seriesId, dueDate)
                )""".trimIndent()
            )
        }
    }
}
