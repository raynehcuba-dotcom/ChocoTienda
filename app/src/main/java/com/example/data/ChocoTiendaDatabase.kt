package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RawMaterialEntity::class,
        SupplierEntity::class,
        PurchaseEntity::class,
        FinishedProductEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        ProductionBatchEntity::class,
        ConsumptionEntity::class,
        SaleEntity::class,
        SaleLineEntity::class,
        AuditLogEntity::class,
        BackupRecordEntity::class,
        AppSettingsEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ChocoTiendaDatabase : RoomDatabase() {
    abstract fun rawMaterialDao(): RawMaterialDao
    abstract fun supplierDao(): SupplierDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun finishedProductDao(): FinishedProductDao
    abstract fun recipeDao(): RecipeDao
    abstract fun productionBatchDao(): ProductionBatchDao
    abstract fun consumptionDao(): ConsumptionDao
    abstract fun saleDao(): SaleDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun backupRecordDao(): BackupRecordDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        const val DB_NAME = "chocotienda.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE finished_products ADD COLUMN photoPath TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var instance: ChocoTiendaDatabase? = null

        fun getInstance(context: Context): ChocoTiendaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChocoTiendaDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }

        fun closeAndResetInstance() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }
    }
}
