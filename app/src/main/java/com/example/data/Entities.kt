package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object PaymentChannel {
    const val EFECTIVO = "EFECTIVO"
    const val TRANSFERENCIA = "TRANSFERENCIA"
}

object RecordStatus {
    const val ACTIVA = "ACTIVA"
    const val CON_VENTAS = "CON_VENTAS"
    const val ANULADA = "ANULADA"
}

object ConsumptionItemType {
    const val MATERIAL = "MATERIAL"
    const val PRODUCT = "PRODUCT"
}

object ConsumptionReason {
    const val MERMA = "MERMA"
    const val CONSUMO_PERSONAL = "CONSUMO_PERSONAL"
}

@Entity(tableName = "raw_materials")
data class RawMaterialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    val unit: String,
    val stock: Double,
    val minStock: Double,
    val avgCost: Double,
    val active: Boolean = true,
)

@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val contact: String = "",
    val phone: String = "",
    val active: Boolean = true,
)

@Entity(tableName = "purchases")
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val supplierId: Long,
    val supplierName: String,
    val materialId: Long,
    val materialName: String,
    val unit: String,
    val quantity: Double,
    val totalAmount: Double,
    val unitCost: Double,
    val paymentChannel: String = PaymentChannel.EFECTIVO,
    val dateMillis: Long,
    val status: String = RecordStatus.ACTIVA,
)

@Entity(tableName = "finished_products")
data class FinishedProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    val stock: Double,
    val avgCost: Double,
    val salePrice: Double,
    val active: Boolean = true,
    val photoPath: String = "",
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    val yieldUnits: Int,
    val salePrice: Double,
    val targetMarginPct: Double,
    val packagingCostPerUnit: Double,
    val laborCost: Double,
    val overheadCost: Double,
    val active: Boolean = true,
)

@Entity(
    tableName = "recipe_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val materialId: Long,
    val materialName: String,
    val unit: String,
    val quantity: Double,
    val isOptional: Boolean = false,
)

@Entity(tableName = "production_batches")
data class ProductionBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchNumber: Int,
    val recipeId: Long,
    val productCode: String,
    val productName: String,
    val batchCount: Int,
    val actualYield: Int,
    val totalCost: Double,
    val unitCost: Double,
    val laborCost: Double,
    val overheadCost: Double,
    val optionalCost: Double,
    val responsible: String,
    val notes: String,
    val producedAtMillis: Long,
    val status: String = RecordStatus.ACTIVA,
    val ingredientsJson: String = "",
)

@Entity(tableName = "consumptions")
data class ConsumptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemType: String,
    val itemId: Long,
    val itemName: String,
    val unit: String,
    val quantity: Double,
    val unitCost: Double,
    val totalCost: Double,
    val reason: String,
    val notes: String = "",
    val cancelReason: String = "",
    val createdAtMillis: Long,
    val status: String = RecordStatus.ACTIVA,
)

@Entity(tableName = "sales")
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticketNumber: Int,
    val primaryProductName: String,
    val totalUnits: Int,
    val subtotal: Double,
    val discountTotal: Double,
    val tip: Double,
    val total: Double,
    val totalCost: Double,
    val margin: Double,
    val paymentChannel: String,
    val notes: String = "",
    val createdAtMillis: Long,
    val status: String = RecordStatus.ACTIVA,
)

@Entity(
    tableName = "sale_lines",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("saleId")],
)
data class SaleLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val productCode: String,
    val productName: String,
    val quantity: Int,
    val unitPrice: Double,
    val unitCost: Double,
    val discount: Double,
    val lineTotal: Double,
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAtMillis: Long,
    val module: String,
    val action: String,
    val detail: String,
)

@Entity(tableName = "backup_records")
data class BackupRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAtMillis: Long,
    val fileName: String,
    val sizeBytes: Long,
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val decimals: Int = 2,
    val allowDiscounts: Boolean = true,
    val currency: String = "CUP",
)
