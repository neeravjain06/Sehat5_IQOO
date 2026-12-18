package com.team1032.sehat5.core.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        PersonEntity::class, ContactEntity::class, CheckSessionEntity::class,
        MeasurementEntity::class, BaselineResetEntity::class, AlertLogEntity::class,
        MedicineEntity::class, DoseLogEntity::class,
    ],
    version = 2,
    exportSchema = true,
    // v2 (18 Dec): medicines + dose log, and two nullable person columns. Additive only, so Room migrates
    // existing phones automatically and keeps every check.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class Sehat5Database : RoomDatabase() {
    abstract fun persons(): PersonDao
    abstract fun contacts(): ContactDao
    abstract fun checks(): CheckDao
    abstract fun meds(): MedicineDao

    companion object {
        const val NAME = "sehat5.db"

        /** Opens the SQLCipher-encrypted database. [passphrase] comes from [com.team1032.sehat5.core.data.DbKeyStore]. */
        fun open(context: Context, passphrase: ByteArray): Sehat5Database {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, Sehat5Database::class.java, NAME)
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .build()
        }
    }
}
