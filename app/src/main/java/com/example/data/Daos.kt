package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RawMaterialDao {
    @Query("SELECT * FROM raw_materials ORDER BY code ASC")
    fun observeAll(): Flow<List<RawMaterialEntity>>

    @Query("SELECT * FROM raw_materials ORDER BY code ASC")
    suspend fun getAll(): List<RawMaterialEntity>

    @Query("SELECT * FROM raw_materials WHERE id = :id")
    suspend fun getById(id: Long): RawMaterialEntity?

    @Query("SELECT * FROM raw_materials WHERE code = :code LIMIT 1")
    suspend fun getByCode(code: String): RawMaterialEntity?

    @Query("SELECT COUNT(*) FROM raw_materials")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RawMaterialEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<RawMaterialEntity>)

    @Update
    suspend fun update(entity: RawMaterialEntity)

    @Query("DELETE FROM raw_materials")
    suspend fun deleteAll()
}

@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers ORDER BY id ASC")
    fun observeAll(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers ORDER BY id ASC")
    suspend fun getAll(): List<SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE id = :id")
    suspend fun getById(id: Long): SupplierEntity?

    @Query("SELECT * FROM suppliers WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): SupplierEntity?

    @Update
    suspend fun update(entity: SupplierEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SupplierEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SupplierEntity>)

    @Query("DELETE FROM suppliers")
    suspend fun deleteAll()
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases ORDER BY dateMillis DESC, id DESC")
    fun observeAll(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases ORDER BY dateMillis DESC, id DESC")
    suspend fun getAll(): List<PurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PurchaseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<PurchaseEntity>)

    @Query("DELETE FROM purchases")
    suspend fun deleteAll()
}

@Dao
interface FinishedProductDao {
    @Query("SELECT * FROM finished_products ORDER BY code ASC")
    fun observeAll(): Flow<List<FinishedProductEntity>>

    @Query("SELECT * FROM finished_products ORDER BY code ASC")
    suspend fun getAll(): List<FinishedProductEntity>

    @Query("SELECT * FROM finished_products WHERE id = :id")
    suspend fun getById(id: Long): FinishedProductEntity?

    @Query("SELECT * FROM finished_products WHERE code = :code LIMIT 1")
    suspend fun getByCode(code: String): FinishedProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FinishedProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<FinishedProductEntity>)

    @Update
    suspend fun update(entity: FinishedProductEntity)

    @Query("DELETE FROM finished_products")
    suspend fun deleteAll()
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes ORDER BY code ASC")
    fun observeAllRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe_ingredients ORDER BY id ASC")
    fun observeAllIngredients(): Flow<List<RecipeIngredientEntity>>

    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun getRecipeById(id: Long): RecipeEntity?

    @Query("SELECT * FROM recipes WHERE code = :code LIMIT 1")
    suspend fun getRecipeByCode(code: String): RecipeEntity?

    @Query("SELECT * FROM recipe_ingredients WHERE recipeId = :recipeId ORDER BY id ASC")
    suspend fun getIngredientsForRecipe(recipeId: Long): List<RecipeIngredientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(entity: RecipeEntity): Long

    @Update
    suspend fun updateRecipe(entity: RecipeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredients(entities: List<RecipeIngredientEntity>)

    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredientsForRecipe(recipeId: Long)

    @Query("DELETE FROM recipes")
    suspend fun deleteAllRecipes()

    @Transaction
    suspend fun upsertRecipeWithIngredients(
        recipe: RecipeEntity,
        ingredients: List<RecipeIngredientEntity>,
    ): Long {
        val id = insertRecipe(recipe)
        deleteIngredientsForRecipe(id)
        if (ingredients.isNotEmpty()) {
            insertIngredients(ingredients.map { it.copy(id = 0, recipeId = id) })
        }
        return id
    }
}

@Dao
interface ProductionBatchDao {
    @Query("SELECT * FROM production_batches ORDER BY producedAtMillis DESC, batchNumber DESC")
    fun observeAll(): Flow<List<ProductionBatchEntity>>

    @Query("SELECT * FROM production_batches ORDER BY producedAtMillis DESC, batchNumber DESC")
    suspend fun getAll(): List<ProductionBatchEntity>

    @Query("SELECT * FROM production_batches WHERE id = :id")
    suspend fun getById(id: Long): ProductionBatchEntity?

    @Query("SELECT COALESCE(MAX(batchNumber), 0) FROM production_batches")
    suspend fun maxBatchNumber(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ProductionBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ProductionBatchEntity>)

    @Update
    suspend fun update(entity: ProductionBatchEntity)

    @Query("DELETE FROM production_batches")
    suspend fun deleteAll()
}

@Dao
interface ConsumptionDao {
    @Query("SELECT * FROM consumptions ORDER BY createdAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<ConsumptionEntity>>

    @Query("SELECT * FROM consumptions ORDER BY createdAtMillis DESC, id DESC")
    suspend fun getAll(): List<ConsumptionEntity>

    @Query("SELECT * FROM consumptions WHERE id = :id")
    suspend fun getById(id: Long): ConsumptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ConsumptionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ConsumptionEntity>)

    @Update
    suspend fun update(entity: ConsumptionEntity)

    @Query("DELETE FROM consumptions")
    suspend fun deleteAll()
}

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales ORDER BY createdAtMillis DESC, ticketNumber DESC")
    fun observeAllSales(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sale_lines ORDER BY id ASC")
    fun observeAllSaleLines(): Flow<List<SaleLineEntity>>

    @Query("SELECT * FROM sales ORDER BY createdAtMillis DESC, ticketNumber DESC")
    suspend fun getAllSales(): List<SaleEntity>

    @Query("SELECT * FROM sale_lines WHERE saleId = :saleId")
    suspend fun getLinesForSale(saleId: Long): List<SaleLineEntity>

    @Query("SELECT * FROM sale_lines ORDER BY id ASC")
    suspend fun getAllSaleLines(): List<SaleLineEntity>

    @Query("SELECT * FROM sales WHERE id = :id")
    suspend fun getById(id: Long): SaleEntity?

    @Query("SELECT COALESCE(MAX(ticketNumber), 0) FROM sales")
    suspend fun maxTicketNumber(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(entity: SaleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLines(entities: List<SaleLineEntity>)

    @Update
    suspend fun updateSale(entity: SaleEntity)

    @Query("DELETE FROM sales")
    suspend fun deleteAllSales()
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAtMillis DESC, id DESC LIMIT 100")
    fun observeRecent(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AuditLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun deleteAll()
}

@Dao
interface BackupRecordDao {
    @Query("SELECT * FROM backup_records ORDER BY createdAtMillis DESC, id DESC LIMIT 30")
    fun observeAll(): Flow<List<BackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BackupRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<BackupRecordEntity>)

    @Query("DELETE FROM backup_records")
    suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: AppSettingsEntity)
}
