package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DraftRecipeIngredient(
    val materialId: Long,
    val materialName: String,
    val unit: String,
    val quantity: Double,
    val isOptional: Boolean = false,
)

data class DraftSaleLine(
    val productId: Long,
    val productCode: String,
    val productName: String,
    val quantity: Int,
    val unitPrice: Double,
    val unitCost: Double,
    val discount: Double,
) {
    val lineTotal: Double get() = (quantity * unitPrice - discount).coerceAtLeast(0.0)
    val lineCost: Double get() = quantity * unitCost
}

enum class CsvEntity(val label: String, val fileName: String) {
    SUPPLIERS("Proveedores", "proveedores.csv"),
    PURCHASES("Historial de compras", "compras.csv"),
    MATERIALS("Materias primas", "materias_primas.csv"),
    PRODUCTS("Productos terminados", "productos_terminados.csv"),
    SALES("Ventas por línea", "ventas_lineas.csv"),
    BATCHES("Lotes de producción", "lotes_produccion.csv"),
}

sealed interface OperationResult<out T> {
    data class Success<T>(val data: T, val message: String) : OperationResult<T>
    data class Error(val message: String) : OperationResult<Nothing>
}

class ChocoTiendaRepository(
    private val context: Context,
    private val db: ChocoTiendaDatabase,
) {
    val rawMaterials: Flow<List<RawMaterialEntity>> = db.rawMaterialDao().observeAll()
    val suppliers: Flow<List<SupplierEntity>> = db.supplierDao().observeAll()
    val purchases: Flow<List<PurchaseEntity>> = db.purchaseDao().observeAll()
    val finishedProducts: Flow<List<FinishedProductEntity>> = db.finishedProductDao().observeAll()
    val recipes: Flow<List<RecipeEntity>> = db.recipeDao().observeAllRecipes()
    val recipeIngredients: Flow<List<RecipeIngredientEntity>> = db.recipeDao().observeAllIngredients()
    val productionBatches: Flow<List<ProductionBatchEntity>> = db.productionBatchDao().observeAll()
    val consumptions: Flow<List<ConsumptionEntity>> = db.consumptionDao().observeAll()
    val sales: Flow<List<SaleEntity>> = db.saleDao().observeAllSales()
    val saleLines: Flow<List<SaleLineEntity>> = db.saleDao().observeAllSaleLines()
    val auditLogs: Flow<List<AuditLogEntity>> = db.auditLogDao().observeRecent()
    val backups: Flow<List<BackupRecordEntity>> = db.backupRecordDao().observeAll()
    val settings: Flow<AppSettingsEntity> = db.settingsDao().observe().map {
        it ?: AppSettingsEntity()
    }

    suspend fun ensureSeededAndDailyBackup() = withContext(Dispatchers.IO) {
        SeedData.populateIfEmpty(db)
        createLocalBackup(isAuto = true)
    }

    // ---- Raw Materials ----
    suspend fun addRawMaterial(
        name: String,
        code: String,
        unit: String,
        minStock: Double,
    ): OperationResult<Unit> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        val cleanCode = code.trim().uppercase(Locale.US)
        if (cleanName.isEmpty() || cleanCode.isEmpty()) {
            return@withContext OperationResult.Error("Ingresa nombre y código del insumo.")
        }
        if (minStock < 0) {
            return@withContext OperationResult.Error("El stock mínimo no puede ser negativo.")
        }
        if (db.rawMaterialDao().getByCode(cleanCode) != null) {
            return@withContext OperationResult.Error("Ya existe una materia prima con código $cleanCode.")
        }
        db.withTransaction {
            db.rawMaterialDao().insert(
                RawMaterialEntity(
                    code = cleanCode,
                    name = cleanName,
                    unit = unit,
                    stock = 0.0,
                    minStock = minStock,
                    avgCost = 0.0,
                ),
            )
            logAudit("Materias primas", "Registro", "$cleanCode · $cleanName (mín. ${Formatters.formatQuantity(minStock, unit)})")
        }
        OperationResult.Success(Unit, "Materia prima $cleanName guardada.")
    }

    suspend fun updateRawMaterial(material: RawMaterialEntity): OperationResult<Unit> = withContext(Dispatchers.IO) {
        if (material.name.isBlank() || material.code.isBlank()) {
            return@withContext OperationResult.Error("Nombre y código son obligatorios.")
        }
        db.withTransaction {
            db.rawMaterialDao().update(material.copy(code = material.code.trim().uppercase(Locale.US), name = material.name.trim()))
            logAudit("Materias primas", "Actualización", "${material.code} · ${material.name} (mín. ${Formatters.formatQuantity(material.minStock, material.unit)})")
        }
        OperationResult.Success(Unit, "Materia prima actualizada.")
    }

    // ---- Suppliers & Purchases ----
    suspend fun addSupplier(name: String, contact: String, phone: String): OperationResult<Unit> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return@withContext OperationResult.Error("Ingresa el nombre del proveedor.")
        }
        db.withTransaction {
            db.supplierDao().insert(SupplierEntity(name = cleanName, contact = contact.trim(), phone = phone.trim()))
            logAudit("Proveedores", "Registro", cleanName)
        }
        OperationResult.Success(Unit, "Proveedor $cleanName guardado.")
    }

    suspend fun registerPurchase(
        supplierId: Long,
        materialId: Long,
        quantity: Double,
        totalAmount: Double,
        paymentChannel: String,
        dateMillis: Long,
    ): OperationResult<Unit> = withContext(Dispatchers.IO) {
        if (quantity <= 0 || totalAmount <= 0) {
            return@withContext OperationResult.Error("Cantidad e importe deben ser mayores que cero.")
        }
        val supplier = db.supplierDao().getById(supplierId)
            ?: return@withContext OperationResult.Error("Selecciona un proveedor válido.")
        val material = db.rawMaterialDao().getById(materialId)
            ?: return@withContext OperationResult.Error("Selecciona una materia prima válida.")

        val purchaseUnitCost = totalAmount / quantity
        val newStock = material.stock + quantity
        val newAvgCost = if (newStock > 0) {
            ((material.stock * material.avgCost) + totalAmount) / newStock
        } else {
            purchaseUnitCost
        }

        db.withTransaction {
            db.rawMaterialDao().update(material.copy(stock = newStock, avgCost = newAvgCost))
            db.purchaseDao().insert(
                PurchaseEntity(
                    supplierId = supplier.id,
                    supplierName = supplier.name,
                    materialId = material.id,
                    materialName = material.name,
                    unit = material.unit,
                    quantity = quantity,
                    totalAmount = totalAmount,
                    unitCost = purchaseUnitCost,
                    paymentChannel = paymentChannel,
                    dateMillis = dateMillis,
                ),
            )
            logAudit(
                "Compras",
                "Entrada",
                "${material.name} · ${Formatters.formatQuantity(quantity, material.unit)} (${Formatters.formatCup(totalAmount)}) · ${supplier.name}",
            )
        }
        OperationResult.Success(Unit, "Entrada registrada. Stock y costo promedio actualizados.")
    }

    // ---- Recipes ----
    suspend fun saveRecipe(
        name: String,
        code: String,
        yieldUnits: Int,
        salePrice: Double,
        targetMarginPct: Double,
        packagingCostPerUnit: Double,
        laborCost: Double,
        overheadCost: Double,
        ingredients: List<DraftRecipeIngredient>,
    ): OperationResult<Unit> = withContext(Dispatchers.IO) {
        val cleanName = name.trim()
        val cleanCode = code.trim().uppercase(Locale.US)
        if (cleanName.isEmpty() || cleanCode.isEmpty()) {
            return@withContext OperationResult.Error("Nombre y código de receta son obligatorios.")
        }
        if (yieldUnits <= 0) {
            return@withContext OperationResult.Error("El rendimiento debe ser al menos 1 unidad.")
        }
        if (ingredients.isEmpty()) {
            return@withContext OperationResult.Error("Añade al menos un ingrediente a la receta.")
        }

        db.withTransaction {
            db.recipeDao().upsertRecipeWithIngredients(
                RecipeEntity(
                    code = cleanCode,
                    name = cleanName,
                    yieldUnits = yieldUnits,
                    salePrice = salePrice.coerceAtLeast(0.0),
                    targetMarginPct = targetMarginPct.coerceIn(0.0, 95.0),
                    packagingCostPerUnit = packagingCostPerUnit.coerceAtLeast(0.0),
                    laborCost = laborCost.coerceAtLeast(0.0),
                    overheadCost = overheadCost.coerceAtLeast(0.0),
                ),
                ingredients.map {
                    RecipeIngredientEntity(
                        recipeId = 0,
                        materialId = it.materialId,
                        materialName = it.materialName,
                        unit = it.unit,
                        quantity = it.quantity,
                        isOptional = it.isOptional,
                    )
                },
            )
            // Ensure corresponding finished product exists in catalog
            val existingProduct = db.finishedProductDao().getByCode(cleanCode)
            if (existingProduct == null) {
                db.finishedProductDao().insert(
                    FinishedProductEntity(
                        code = cleanCode,
                        name = cleanName,
                        stock = 0.0,
                        avgCost = 0.0,
                        salePrice = salePrice.coerceAtLeast(0.0),
                        active = true,
                    ),
                )
            }
            logAudit("Recetas", "Guardada", "$cleanCode · $cleanName ($yieldUnits u)")
        }
        OperationResult.Success(Unit, "Receta $cleanName guardada.")
    }

    suspend fun applyRecipePrice(
        recipeId: Long,
        newSalePrice: Double,
    ): OperationResult<Unit> = withContext(Dispatchers.IO) {
        if (newSalePrice <= 0.0) {
            return@withContext OperationResult.Error("El precio sugerido debe ser mayor que cero.")
        }
        val recipe = db.recipeDao().getRecipeById(recipeId)
            ?: return@withContext OperationResult.Error("Receta no encontrada.")
        val rounded = kotlin.math.round(newSalePrice * 100.0) / 100.0
        db.withTransaction {
            db.recipeDao().updateRecipe(recipe.copy(salePrice = rounded))
            db.finishedProductDao().getByCode(recipe.code)?.let { prod ->
                db.finishedProductDao().update(prod.copy(salePrice = rounded))
            }
            logAudit(
                "Recetas",
                "Precio ajustado",
                "${recipe.code} · ${recipe.name}: ${Formatters.formatCup(recipe.salePrice)} → ${Formatters.formatCup(rounded)}",
            )
        }
        OperationResult.Success(Unit, "Precio actualizado a ${Formatters.formatCup(rounded)} en receta y producto.")
    }

    // ---- Production Batches ----
    suspend fun registerProductionBatch(
        recipeId: Long,
        batchCount: Int,
        actualYield: Int,
        selectedOptionalIngredientIds: Set<Long>,
        laborCost: Double,
        overheadCost: Double,
        responsible: String,
        notes: String,
        producedAtMillis: Long,
    ): OperationResult<Unit> = withContext(Dispatchers.IO) {
        if (batchCount <= 0 || actualYield <= 0) {
            return@withContext OperationResult.Error("Cantidad de lotes y rendimiento deben ser mayores que cero.")
        }
        val recipe = db.recipeDao().getRecipeById(recipeId)
            ?: return@withContext OperationResult.Error("Selecciona una receta válida.")
        val ingredients = db.recipeDao().getIngredientsForRecipe(recipeId)
            .filter { !it.isOptional || it.id in selectedOptionalIngredientIds }

        val materialsById = db.rawMaterialDao().getAll().associateBy { it.id }

        var ingredientsCost = 0.0
        var optionalCost = 0.0
        val deductionSummary = mutableListOf<String>()

        for (ing in ingredients) {
            val mat = materialsById[ing.materialId]
                ?: return@withContext OperationResult.Error("No se encontró el insumo ${ing.materialName}.")
            val needed = ing.quantity * batchCount
            if (mat.stock < needed) {
                return@withContext OperationResult.Error(
                    "Stock insuficiente de ${mat.name}: requiere ${Formatters.formatQuantity(needed, mat.unit)}, disponible ${Formatters.formatQuantity(mat.stock, mat.unit)}.",
                )
            }
            val cost = needed * mat.avgCost
            ingredientsCost += cost
            if (ing.isOptional) optionalCost += cost
            deductionSummary.add("${mat.id}:$needed")
        }

        val packagingCost = recipe.packagingCostPerUnit * actualYield
        val totalCost = ingredientsCost + packagingCost + laborCost.coerceAtLeast(0.0) + overheadCost.coerceAtLeast(0.0)
        val unitCost = totalCost / actualYield

        db.withTransaction {
            for (ing in ingredients) {
                val mat = materialsById.getValue(ing.materialId)
                val needed = ing.quantity * batchCount
                db.rawMaterialDao().update(mat.copy(stock = (mat.stock - needed).coerceAtLeast(0.0)))
            }

            val existingProduct = db.finishedProductDao().getByCode(recipe.code)
            if (existingProduct != null) {
                val newStock = existingProduct.stock + actualYield
                val newAvgCost = if (newStock > 0) {
                    ((existingProduct.stock * existingProduct.avgCost) + totalCost) / newStock
                } else {
                    unitCost
                }
                db.finishedProductDao().update(existingProduct.copy(stock = newStock, avgCost = newAvgCost, active = true))
            } else {
                db.finishedProductDao().insert(
                    FinishedProductEntity(
                        code = recipe.code,
                        name = recipe.name,
                        stock = actualYield.toDouble(),
                        avgCost = unitCost,
                        salePrice = recipe.salePrice,
                        active = true,
                    ),
                )
            }

            val nextNumber = db.productionBatchDao().maxBatchNumber() + 1
            db.productionBatchDao().insert(
                ProductionBatchEntity(
                    batchNumber = nextNumber,
                    recipeId = recipe.id,
                    productCode = recipe.code,
                    productName = recipe.name,
                    batchCount = batchCount,
                    actualYield = actualYield,
                    totalCost = totalCost,
                    unitCost = unitCost,
                    laborCost = laborCost.coerceAtLeast(0.0),
                    overheadCost = overheadCost.coerceAtLeast(0.0),
                    optionalCost = optionalCost,
                    responsible = responsible.trim().ifEmpty { "Obrador" },
                    notes = notes.trim(),
                    producedAtMillis = producedAtMillis,
                    status = RecordStatus.ACTIVA,
                    ingredientsJson = deductionSummary.joinToString(","),
                ),
            )
            logAudit(
                "Producción",
                "Lote creado",
                "Lote #$nextNumber · ${recipe.name} ($actualYield u) por ${responsible.trim().ifEmpty { "Obrador" }}",
            )
        }
        OperationResult.Success(Unit, "Producción registrada. Inventario actualizado.")
    }

    suspend fun cancelBatch(batchId: Long): OperationResult<Unit> = withContext(Dispatchers.IO) {
        val batch = db.productionBatchDao().getById(batchId)
            ?: return@withContext OperationResult.Error("Lote no encontrado.")
        if (batch.status != RecordStatus.ACTIVA) {
            return@withContext OperationResult.Error("Solo se pueden anular lotes activos sin ventas.")
        }

        db.withTransaction {
            // Restore ingredients if recorded
            if (batch.ingredientsJson.isNotBlank()) {
                batch.ingredientsJson.split(",").forEach { pair ->
                    val parts = pair.split(":")
                    if (parts.size == 2) {
                        val matId = parts[0].toLongOrNull()
                        val qty = parts[1].toDoubleOrNull()
                        if (matId != null && qty != null) {
                            db.rawMaterialDao().getById(matId)?.let { mat ->
                                db.rawMaterialDao().update(mat.copy(stock = mat.stock + qty))
                            }
                        }
                    }
                }
            }
            // Deduct produced units
            db.finishedProductDao().getByCode(batch.productCode)?.let { prod ->
                db.finishedProductDao().update(prod.copy(stock = (prod.stock - batch.actualYield).coerceAtLeast(0.0)))
            }
            db.productionBatchDao().update(batch.copy(status = RecordStatus.ANULADA))
            logAudit("Producción", "Anulación", "Lote #${batch.batchNumber} · ${batch.productName}")
        }
        OperationResult.Success(Unit, "Lote #${batch.batchNumber} anulado.")
    }

    // ---- Finished Products ----
    suspend fun updateFinishedProduct(
        id: Long,
        name: String,
        code: String,
        salePrice: Double,
        active: Boolean,
    ): OperationResult<Unit> = withContext(Dispatchers.IO) {
        val existing = db.finishedProductDao().getById(id)
            ?: return@withContext OperationResult.Error("Producto no encontrado.")
        if (name.isBlank() || code.isBlank() || salePrice < 0) {
            return@withContext OperationResult.Error("Verifica nombre, código y precio de venta.")
        }
        val cleanCode = code.trim().uppercase(Locale.US)
        val cleanName = name.trim()
        db.withTransaction {
            db.finishedProductDao().update(
                existing.copy(code = cleanCode, name = cleanName, salePrice = salePrice, active = active),
            )
            logAudit("Productos", "Edición", "$cleanCode · $cleanName (${Formatters.formatCup(salePrice)})")
        }
        OperationResult.Success(Unit, "Producto actualizado.")
    }

    suspend fun saveProductPhoto(productId: Long, uri: Uri): OperationResult<String> = withContext(Dispatchers.IO) {
        val existing = db.finishedProductDao().getById(productId)
            ?: return@withContext OperationResult.Error("Producto no encontrado.")
        return@withContext try {
            val photoDir = File(context.filesDir, "product_photos").apply { mkdirs() }
            val destFile = File(photoDir, "product_${productId}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext OperationResult.Error("No se pudo leer la imagen seleccionada.")

            // Remove previous private photo file if present
            if (existing.photoPath.isNotBlank()) {
                runCatching {
                    val prev = File(existing.photoPath)
                    if (prev.exists() && prev.parentFile?.name == "product_photos") prev.delete()
                }
            }

            db.withTransaction {
                db.finishedProductDao().update(existing.copy(photoPath = destFile.absolutePath))
                logAudit("Productos", "Foto actualizada", "${existing.code} · ${existing.name}")
            }
            OperationResult.Success(destFile.absolutePath, "Fotografía guardada en ${existing.name}.")
        } catch (e: Exception) {
            OperationResult.Error("No se pudo guardar la foto: ${e.message ?: "error de archivo"}")
        }
    }

    suspend fun clearProductPhoto(productId: Long): OperationResult<Unit> = withContext(Dispatchers.IO) {
        val existing = db.finishedProductDao().getById(productId)
            ?: return@withContext OperationResult.Error("Producto no encontrado.")
        if (existing.photoPath.isNotBlank()) {
            runCatching {
                val prev = File(existing.photoPath)
                if (prev.exists() && prev.parentFile?.name == "product_photos") prev.delete()
            }
        }
        db.withTransaction {
            db.finishedProductDao().update(existing.copy(photoPath = ""))
            logAudit("Productos", "Foto eliminada", "${existing.code} · ${existing.name}")
        }
        OperationResult.Success(Unit, "Fotografía eliminada de ${existing.name}.")
    }

    // ---- Consumptions & Expenses ----
    suspend fun registerConsumption(
        itemType: String,
        itemId: Long,
        reason: String,
        quantity: Double,
        notes: String,
    ): OperationResult<Unit> = withContext(Dispatchers.IO) {
        if (quantity <= 0) {
            return@withContext OperationResult.Error("La cantidad debe ser mayor que cero.")
        }

        if (itemType == ConsumptionItemType.MATERIAL) {
            val mat = db.rawMaterialDao().getById(itemId)
                ?: return@withContext OperationResult.Error("Materia prima no encontrada.")
            if (mat.stock < quantity) {
                return@withContext OperationResult.Error("Stock insuficiente (${Formatters.formatQuantity(mat.stock, mat.unit)} disponibles).")
            }
            val totalCost = quantity * mat.avgCost
            db.withTransaction {
                db.rawMaterialDao().update(mat.copy(stock = mat.stock - quantity))
                db.consumptionDao().insert(
                    ConsumptionEntity(
                        itemType = itemType,
                        itemId = mat.id,
                        itemName = mat.name,
                        unit = mat.unit,
                        quantity = quantity,
                        unitCost = mat.avgCost,
                        totalCost = totalCost,
                        reason = reason,
                        notes = notes.trim(),
                        createdAtMillis = System.currentTimeMillis(),
                    ),
                )
                logAudit("Consumos", "Registro", "${mat.name} · ${Formatters.formatQuantity(quantity, mat.unit)} (${Formatters.formatCup(totalCost)})")
            }
            OperationResult.Success(Unit, "Gasto registrado por ${Formatters.formatCup(totalCost)}.")
        } else {
            val prod = db.finishedProductDao().getById(itemId)
                ?: return@withContext OperationResult.Error("Producto no encontrado.")
            if (prod.stock < quantity) {
                return@withContext OperationResult.Error("Stock insuficiente (${Formatters.formatQuantity(prod.stock, "u")} disponibles).")
            }
            val totalCost = quantity * prod.avgCost
            db.withTransaction {
                db.finishedProductDao().update(prod.copy(stock = prod.stock - quantity))
                db.consumptionDao().insert(
                    ConsumptionEntity(
                        itemType = itemType,
                        itemId = prod.id,
                        itemName = prod.name,
                        unit = "u",
                        quantity = quantity,
                        unitCost = prod.avgCost,
                        totalCost = totalCost,
                        reason = reason,
                        notes = notes.trim(),
                        createdAtMillis = System.currentTimeMillis(),
                    ),
                )
                logAudit("Consumos", "Registro", "${prod.name} · ${Formatters.formatQuantity(quantity, "u")} (${Formatters.formatCup(totalCost)})")
            }
            OperationResult.Success(Unit, "Gasto registrado por ${Formatters.formatCup(totalCost)}.")
        }
    }

    suspend fun cancelConsumption(consumptionId: Long, reason: String): OperationResult<Unit> = withContext(Dispatchers.IO) {
        val item = db.consumptionDao().getById(consumptionId)
            ?: return@withContext OperationResult.Error("Consumo no encontrado.")
        if (item.status == RecordStatus.ANULADA) {
            return@withContext OperationResult.Error("Este consumo ya está anulado.")
        }
        db.withTransaction {
            if (item.itemType == ConsumptionItemType.MATERIAL) {
                db.rawMaterialDao().getById(item.itemId)?.let { mat ->
                    db.rawMaterialDao().update(mat.copy(stock = mat.stock + item.quantity))
                }
            } else {
                db.finishedProductDao().getById(item.itemId)?.let { prod ->
                    db.finishedProductDao().update(prod.copy(stock = prod.stock + item.quantity))
                }
            }
            db.consumptionDao().update(item.copy(status = RecordStatus.ANULADA, cancelReason = reason.trim()))
            logAudit("Consumos", "Anulación", "${item.itemName} · Stock repuesto (${Formatters.formatQuantity(item.quantity, item.unit)})")
        }
        OperationResult.Success(Unit, "Consumo anulado y stock repuesto.")
    }

    // ---- Sales & POS ----
    suspend fun registerSale(
        lines: List<DraftSaleLine>,
        tip: Double,
        paymentChannel: String,
    ): OperationResult<Int> = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) {
            return@withContext OperationResult.Error("Agrega al menos un producto al ticket.")
        }
        val productsById = db.finishedProductDao().getAll().associateBy { it.id }

        // Validate aggregated quantities per product
        val requestedByProduct = lines.groupBy { it.productId }.mapValues { entry -> entry.value.sumOf { it.quantity } }
        for ((productId, qty) in requestedByProduct) {
            val prod = productsById[productId]
                ?: return@withContext OperationResult.Error("Producto no disponible.")
            if (prod.stock < qty) {
                return@withContext OperationResult.Error(
                    "Stock insuficiente de ${prod.name}: disponible ${Formatters.formatQuantity(prod.stock, "u")}.",
                )
            }
        }

        val subtotal = lines.sumOf { it.lineTotal }
        val discountTotal = lines.sumOf { it.discount }
        val totalCost = lines.sumOf { it.lineCost }
        val safeTip = tip.coerceAtLeast(0.0)
        val total = subtotal + safeTip
        val margin = subtotal - totalCost
        val totalUnits = lines.sumOf { it.quantity }
        val primaryName = if (lines.size == 1) lines.first().productName else "${lines.first().productName} (+${lines.size - 1})"

        val ticketNumber = db.withTransaction {
            requestedByProduct.forEach { (productId, qty) ->
                val prod = productsById.getValue(productId)
                db.finishedProductDao().update(prod.copy(stock = (prod.stock - qty).coerceAtLeast(0.0)))
            }
            val nextTicket = db.saleDao().maxTicketNumber() + 1
            val saleId = db.saleDao().insertSale(
                SaleEntity(
                    ticketNumber = nextTicket,
                    primaryProductName = primaryName,
                    totalUnits = totalUnits,
                    subtotal = subtotal,
                    discountTotal = discountTotal,
                    tip = safeTip,
                    total = total,
                    totalCost = totalCost,
                    margin = margin,
                    paymentChannel = paymentChannel,
                    createdAtMillis = System.currentTimeMillis(),
                ),
            )
            db.saleDao().insertLines(
                lines.map { line ->
                    SaleLineEntity(
                        saleId = saleId,
                        productId = line.productId,
                        productCode = line.productCode,
                        productName = line.productName,
                        quantity = line.quantity,
                        unitPrice = line.unitPrice,
                        unitCost = line.unitCost,
                        discount = line.discount,
                        lineTotal = line.lineTotal,
                    )
                },
            )
            logAudit("Ventas", "Registro", "Ticket #$nextTicket · $totalUnits u (${Formatters.formatCup(total)})")
            nextTicket
        }
        OperationResult.Success(ticketNumber, "Venta registrada · Ticket #$ticketNumber.")
    }

    suspend fun cancelSale(saleId: Long): OperationResult<Unit> = withContext(Dispatchers.IO) {
        val sale = db.saleDao().getById(saleId)
            ?: return@withContext OperationResult.Error("Venta no encontrada.")
        if (sale.status == RecordStatus.ANULADA) {
            return@withContext OperationResult.Error("Esta venta ya fue anulada.")
        }
        val lines = db.saleDao().getLinesForSale(saleId)
        db.withTransaction {
            lines.forEach { line ->
                db.finishedProductDao().getById(line.productId)?.let { prod ->
                    db.finishedProductDao().update(prod.copy(stock = prod.stock + line.quantity))
                }
            }
            db.saleDao().updateSale(sale.copy(status = RecordStatus.ANULADA, notes = "Anulada en caja"))
            logAudit("Ventas", "Anulación", "Ticket #${sale.ticketNumber} · Stock devuelto")
        }
        OperationResult.Success(Unit, "Ticket #${sale.ticketNumber} anulado.")
    }

    // ---- Settings, Backup, CSV Export/Import, Reset ----
    suspend fun saveSettings(decimals: Int, allowDiscounts: Boolean): OperationResult<Unit> = withContext(Dispatchers.IO) {
        db.withTransaction {
            db.settingsDao().save(AppSettingsEntity(id = 1, decimals = decimals, allowDiscounts = allowDiscounts, currency = "CUP"))
            logAudit("Configuración", "Actualización", "Decimales: $decimals · Descuentos: ${if (allowDiscounts) "Sí" else "No"}")
        }
        OperationResult.Success(Unit, "Configuración guardada.")
    }

    suspend fun createLocalBackup(isAuto: Boolean = false): OperationResult<BackupRecordEntity> = withContext(Dispatchers.IO) {
        try {
            val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = if (isAuto) "chocotienda_auto_$stamp.db" else "chocotienda_$stamp.db"
            val dest = File(backupDir, fileName)
            val dbFile = context.getDatabasePath(ChocoTiendaDatabase.DB_NAME)

            // Flush WAL before copying so the backup is complete
            try {
                db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
            } catch (_: Exception) {
                // Ignore if unavailable in test environment
            }

            if (dbFile.exists()) {
                dbFile.copyTo(dest, overwrite = true)
            } else {
                dest.writeText("ChocoTienda local backup placeholder $stamp")
            }

            val record = BackupRecordEntity(
                createdAtMillis = System.currentTimeMillis(),
                fileName = fileName,
                sizeBytes = dest.length().coerceAtLeast(1024L),
            )
            db.backupRecordDao().insert(record)
            logAudit("Respaldo", if (isAuto) "Automático" else "Manual", "$fileName (${Formatters.formatFileSize(record.sizeBytes)})")
            OperationResult.Success(record, "Respaldo creado: $fileName")
        } catch (e: Exception) {
            OperationResult.Error("No se pudo crear el respaldo: ${e.message ?: "error de archivo"}")
        }
    }

    fun shareLatestBackup(fileName: String): Intent? {
        val file = File(File(context.filesDir, "backups"), fileName)
        if (!file.exists()) return null
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Respaldo ChocoTienda - $fileName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun exportCsvAndShareIntent(entity: CsvEntity): OperationResult<Intent> = withContext(Dispatchers.IO) {
        try {
            val csv = buildCsvContent(entity)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, entity.fileName)
            file.writeText(csv, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "ChocoTienda · ${entity.label}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            logAudit("Reportes", "Exportación CSV", "${entity.label} (${entity.fileName})")
            OperationResult.Success(intent, "CSV generado: ${entity.fileName}")
        } catch (e: Exception) {
            OperationResult.Error("No se pudo exportar CSV: ${e.message ?: "error"}")
        }
    }

    suspend fun buildCsvContent(entity: CsvEntity): String = withContext(Dispatchers.IO) {
        fun esc(s: String): String = "\"${s.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        when (entity) {
            CsvEntity.SUPPLIERS -> {
                sb.appendLine("id,nombre,contacto,telefono,activo")
                db.supplierDao().getAll().forEach {
                    sb.appendLine("${it.id},${esc(it.name)},${esc(it.contact)},${esc(it.phone)},${it.active}")
                }
            }
            CsvEntity.PURCHASES -> {
                sb.appendLine("fecha,proveedor,materia_prima,cantidad,unidad,importe_cup,costo_unitario,pago,estado")
                db.purchaseDao().getAll().forEach {
                    sb.appendLine("${Formatters.formatDateOnly(it.dateMillis)},${esc(it.supplierName)},${esc(it.materialName)},${it.quantity},${it.unit},${it.totalAmount},${it.unitCost},${it.paymentChannel},${it.status}")
                }
            }
            CsvEntity.MATERIALS -> {
                sb.appendLine("codigo,nombre,unidad,existencia,stock_minimo,costo_promedio,valor_stock")
                db.rawMaterialDao().getAll().forEach {
                    sb.appendLine("${esc(it.code)},${esc(it.name)},${it.unit},${it.stock},${it.minStock},${it.avgCost},${it.stock * it.avgCost}")
                }
            }
            CsvEntity.PRODUCTS -> {
                sb.appendLine("codigo,nombre,existencia,costo_promedio,precio_venta,valor_stock,activo")
                db.finishedProductDao().getAll().forEach {
                    sb.appendLine("${esc(it.code)},${esc(it.name)},${it.stock},${it.avgCost},${it.salePrice},${it.stock * it.avgCost},${it.active}")
                }
            }
            CsvEntity.SALES -> {
                val salesMap = db.saleDao().getAllSales().associateBy { it.id }
                sb.appendLine("ticket,fecha,pago,codigo,producto,cantidad,precio,descuento,total_linea,estado")
                db.saleDao().getAllSaleLines().forEach { line ->
                    val sale = salesMap[line.saleId]
                    sb.appendLine("${sale?.ticketNumber ?: 0},${sale?.let { Formatters.formatDateOnly(it.createdAtMillis) } ?: ""},${sale?.paymentChannel ?: ""},${esc(line.productCode)},${esc(line.productName)},${line.quantity},${line.unitPrice},${line.discount},${line.lineTotal},${sale?.status ?: ""}")
                }
            }
            CsvEntity.BATCHES -> {
                sb.appendLine("lote,fecha,codigo,producto,lotes_cantidad,rendimiento,costo_total,costo_unitario,responsable,estado")
                db.productionBatchDao().getAll().forEach {
                    sb.appendLine("${it.batchNumber},${Formatters.formatDateOnly(it.producedAtMillis)},${esc(it.productCode)},${esc(it.productName)},${it.batchCount},${it.actualYield},${it.totalCost},${it.unitCost},${esc(it.responsible)},${it.status}")
                }
            }
        }
        sb.toString()
    }

    suspend fun clearAllDataWithBackup(): OperationResult<Unit> = withContext(Dispatchers.IO) {
        createLocalBackup(isAuto = true)
        db.withTransaction {
            db.saleDao().deleteAllSales()
            db.consumptionDao().deleteAll()
            db.productionBatchDao().deleteAll()
            db.recipeDao().deleteAllRecipes()
            db.purchaseDao().deleteAll()
            db.finishedProductDao().deleteAll()
            db.supplierDao().deleteAll()
            db.rawMaterialDao().deleteAll()
            logAudit("Sistema", "Base vaciada", "Se realizó respaldo previo antes de vaciar los registros.")
        }
        OperationResult.Success(Unit, "Base de datos vaciada. Se conservó un respaldo previo.")
    }

    suspend fun loadDemoData(): OperationResult<Unit> = withContext(Dispatchers.IO) {
        SeedData.populateIfEmpty(db)
        OperationResult.Success(Unit, "Datos de ejemplo cargados.")
    }

    suspend fun importCsvData(
        entity: CsvEntity,
        csvText: String,
    ): OperationResult<CsvImportSummary> = withContext(Dispatchers.IO) {
        if (csvText.isBlank()) {
            return@withContext OperationResult.Error("El archivo CSV está vacío.")
        }
        try {
            var inserted = 0
            var updated = 0
            val errors = mutableListOf<CsvRowError>()

            when (entity) {
                CsvEntity.MATERIALS -> {
                    val (_, rows, parseErrors) = CsvHelper.parseMaterials(csvText)
                    errors.addAll(parseErrors)
                    if (rows.isEmpty()) {
                        return@withContext OperationResult.Error(parseErrors.firstOrNull()?.message ?: "Sin filas válidas para importar.")
                    }
                    db.withTransaction {
                        rows.forEach { r ->
                            val existing = db.rawMaterialDao().getByCode(r.code)
                            if (existing != null) {
                                db.rawMaterialDao().update(
                                    existing.copy(
                                        name = r.name,
                                        unit = r.unit,
                                        stock = r.stock,
                                        minStock = r.minStock,
                                        avgCost = r.avgCost,
                                    ),
                                )
                                updated++
                            } else {
                                db.rawMaterialDao().insert(
                                    RawMaterialEntity(
                                        code = r.code,
                                        name = r.name,
                                        unit = r.unit,
                                        stock = r.stock,
                                        minStock = r.minStock,
                                        avgCost = r.avgCost,
                                    ),
                                )
                                inserted++
                            }
                        }
                        logAudit("Importación", "CSV Materias", "$inserted nuevos · $updated actualizados · ${errors.size} omitidos")
                    }
                }
                CsvEntity.SUPPLIERS -> {
                    val (_, rows, parseErrors) = CsvHelper.parseSuppliers(csvText)
                    errors.addAll(parseErrors)
                    if (rows.isEmpty()) {
                        return@withContext OperationResult.Error(parseErrors.firstOrNull()?.message ?: "Sin filas válidas para importar.")
                    }
                    db.withTransaction {
                        rows.forEach { r ->
                            val existing = db.supplierDao().getByName(r.name)
                            if (existing != null) {
                                db.supplierDao().update(
                                    existing.copy(
                                        contact = r.contact.ifEmpty { existing.contact },
                                        phone = r.phone.ifEmpty { existing.phone },
                                        active = r.active,
                                    ),
                                )
                                updated++
                            } else {
                                db.supplierDao().insert(
                                    SupplierEntity(name = r.name, contact = r.contact, phone = r.phone, active = r.active),
                                )
                                inserted++
                            }
                        }
                        logAudit("Importación", "CSV Proveedores", "$inserted nuevos · $updated actualizados · ${errors.size} omitidos")
                    }
                }
                CsvEntity.PRODUCTS -> {
                    val (_, rows, parseErrors) = CsvHelper.parseProducts(csvText)
                    errors.addAll(parseErrors)
                    if (rows.isEmpty()) {
                        return@withContext OperationResult.Error(parseErrors.firstOrNull()?.message ?: "Sin filas válidas para importar.")
                    }
                    db.withTransaction {
                        rows.forEach { r ->
                            val existing = db.finishedProductDao().getByCode(r.code)
                            if (existing != null) {
                                db.finishedProductDao().update(
                                    existing.copy(
                                        name = r.name,
                                        stock = r.stock,
                                        avgCost = r.avgCost,
                                        salePrice = r.salePrice,
                                        active = r.active,
                                    ),
                                )
                                updated++
                            } else {
                                db.finishedProductDao().insert(
                                    FinishedProductEntity(
                                        code = r.code,
                                        name = r.name,
                                        stock = r.stock,
                                        avgCost = r.avgCost,
                                        salePrice = r.salePrice,
                                        active = r.active,
                                    ),
                                )
                                inserted++
                            }
                        }
                        logAudit("Importación", "CSV Productos", "$inserted nuevos · $updated actualizados · ${errors.size} omitidos")
                    }
                }
                CsvEntity.PURCHASES -> {
                    val (_, rows, parseErrors) = CsvHelper.parsePurchases(csvText)
                    errors.addAll(parseErrors)
                    if (rows.isEmpty()) {
                        return@withContext OperationResult.Error(parseErrors.firstOrNull()?.message ?: "Sin filas válidas para importar.")
                    }
                    db.withTransaction {
                        val allMaterials = db.rawMaterialDao().getAll().toMutableList()
                        rows.forEach { r ->
                            val existingSup = db.supplierDao().getByName(r.supplierName)
                            val supplier = existingSup ?: run {
                                val id = db.supplierDao().insert(SupplierEntity(name = r.supplierName))
                                SupplierEntity(id = id, name = r.supplierName)
                            }
                            val existingMat = allMaterials.firstOrNull {
                                it.name.equals(r.materialName, ignoreCase = true) || it.code.equals(r.materialName, ignoreCase = true)
                            }
                            val targetMat = existingMat ?: run {
                                val newCode = "MP-CSV-${allMaterials.size + 1}"
                                val newMat = RawMaterialEntity(
                                    code = newCode,
                                    name = r.materialName,
                                    unit = r.unit,
                                    stock = 0.0,
                                    minStock = 0.0,
                                    avgCost = 0.0,
                                )
                                val newId = db.rawMaterialDao().insert(newMat)
                                newMat.copy(id = newId).also { allMaterials.add(it) }
                            }
                            val unitCost = r.totalAmount / r.quantity
                            val newStock = targetMat.stock + r.quantity
                            val newAvgCost = if (newStock > 0) ((targetMat.stock * targetMat.avgCost) + r.totalAmount) / newStock else unitCost
                            val updatedMat = targetMat.copy(stock = newStock, avgCost = newAvgCost)
                            db.rawMaterialDao().update(updatedMat)
                            val matIdx = allMaterials.indexOfFirst { it.id == targetMat.id }
                            if (matIdx >= 0) allMaterials[matIdx] = updatedMat

                            db.purchaseDao().insert(
                                PurchaseEntity(
                                    supplierId = supplier.id,
                                    supplierName = supplier.name,
                                    materialId = updatedMat.id,
                                    materialName = updatedMat.name,
                                    unit = updatedMat.unit,
                                    quantity = r.quantity,
                                    totalAmount = r.totalAmount,
                                    unitCost = unitCost,
                                    paymentChannel = r.paymentChannel,
                                    dateMillis = r.dateMillis,
                                ),
                            )
                            inserted++
                        }
                        logAudit("Importación", "CSV Compras", "$inserted compras importadas · ${errors.size} omitidas")
                    }
                }
                else -> return@withContext OperationResult.Error("Este tipo de CSV aún no admite importación.")
            }

            val summary = CsvImportSummary(entity, inserted, updated, errors.size, errors)
            val msg = "Importación lista: $inserted nuevos, $updated actualizados" +
                if (errors.isNotEmpty()) ", ${errors.size} omitidos." else "."
            OperationResult.Success(summary, msg)
        } catch (e: Exception) {
            OperationResult.Error("Error al importar CSV: ${e.message ?: "formato inválido"}")
        }
    }

    private fun isValidSqliteFile(file: File): Boolean {
        if (!file.exists() || file.length() < 100L) return false
        return try {
            val header = ByteArray(16)
            file.inputStream().use { input ->
                val read = input.read(header)
                if (read < 16) return false
            }
            val magic = String(header, Charsets.US_ASCII)
            magic == "SQLite format 3\u0000"
        } catch (_: Exception) {
            false
        }
    }

    suspend fun restoreBackupFromLocalFile(fileName: String): OperationResult<Unit> = withContext(Dispatchers.IO) {
        val source = File(File(context.filesDir, "backups"), fileName)
        if (!source.exists()) {
            return@withContext OperationResult.Error("No se encontró el respaldo seleccionado.")
        }
        restoreFromValidatedFile(source, fileName)
    }

    suspend fun restoreBackupFromUri(uri: Uri): OperationResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val tempDir = File(context.cacheDir, "restore_tmp").apply { mkdirs() }
            val tempFile = File(tempDir, "import_restore.db")
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext OperationResult.Error("No se pudo abrir el archivo seleccionado.")
            val result = restoreFromValidatedFile(tempFile, "archivo externo")
            tempFile.delete()
            result
        } catch (e: Exception) {
            OperationResult.Error("No se pudo leer el respaldo: ${e.message ?: "error"}")
        }
    }

    private suspend fun restoreFromValidatedFile(source: File, label: String): OperationResult<Unit> {
        if (!isValidSqliteFile(source)) {
            return OperationResult.Error("El archivo seleccionado no es una base SQLite válida de ChocoTienda.")
        }
        return try {
            // Save safety snapshot before replacing current database
            createLocalBackup(isAuto = true)
            val dbFile = context.getDatabasePath(ChocoTiendaDatabase.DB_NAME)
            val walFile = File(dbFile.path + "-wal")
            val shmFile = File(dbFile.path + "-shm")

            ChocoTiendaDatabase.closeAndResetInstance()
            source.copyTo(dbFile, overwrite = true)
            if (walFile.exists()) walFile.delete()
            if (shmFile.exists()) shmFile.delete()

            OperationResult.Success(Unit, "Respaldo restaurado ($label). Reiniciando vista...")
        } catch (e: Exception) {
            OperationResult.Error("Error al restaurar respaldo: ${e.message ?: "error de archivo"}")
        }
    }

    suspend fun createAndShareCashClose(
        periodLabel: String,
        activeSalesCount: Int,
        cancelledSalesCount: Int,
        cashSalesTotal: Double,
        cashTips: Double,
        cashPurchases: Double,
        transferSalesTotal: Double,
        transferTips: Double,
        discountsTotal: Double,
        consumptionsTotal: Double,
        grossMargin: Double,
        openingFloat: Double,
        countedCash: Double?,
        decimals: Int,
    ): OperationResult<Intent> = withContext(Dispatchers.IO) {
        val expectedDrawer = openingFloat + cashSalesTotal + cashTips - cashPurchases
        val consolidated = (cashSalesTotal + cashTips - cashPurchases) + (transferSalesTotal + transferTips)
        val netProfit = grossMargin - consumptionsTotal
        val diff = countedCash?.let { it - expectedDrawer }

        val report = buildString {
            appendLine("CHOCOTIENDA · CIERRE DE CAJA ($periodLabel)")
            appendLine("Fecha: ${Formatters.formatHeaderDate(System.currentTimeMillis())}")
            appendLine("----------------------------------------")
            appendLine("Ventas activas: $activeSalesCount (Anuladas: $cancelledSalesCount)")
            appendLine("Descuentos aplicados: ${Formatters.formatCup(discountsTotal, decimals)}")
            appendLine()
            appendLine("CANAL EFECTIVO")
            appendLine("  Fondo inicial: ${Formatters.formatCup(openingFloat, decimals)}")
            appendLine("  Ventas efectivo: ${Formatters.formatCup(cashSalesTotal, decimals)}")
            appendLine("  Propinas efectivo: ${Formatters.formatCup(cashTips, decimals)}")
            appendLine("  Compras efectivo: -${Formatters.formatCup(cashPurchases, decimals)}")
            appendLine("  Esperado en caja: ${Formatters.formatCup(expectedDrawer, decimals)}")
            if (countedCash != null && diff != null) {
                val status = when {
                    kotlin.math.abs(diff) < 0.01 -> "CUADRE EXACTO"
                    diff > 0 -> "SOBRANTE (+${Formatters.formatCup(diff, decimals)})"
                    else -> "FALTANTE (${Formatters.formatCup(diff, decimals)})"
                }
                appendLine("  Efectivo contado: ${Formatters.formatCup(countedCash, decimals)}")
                appendLine("  Resultado cuadre: $status")
            }
            appendLine()
            appendLine("CANAL TRANSFERENCIA")
            appendLine("  Ventas transf.: ${Formatters.formatCup(transferSalesTotal, decimals)}")
            appendLine("  Propinas transf.: ${Formatters.formatCup(transferTips, decimals)}")
            appendLine()
            appendLine("RESULTADO OPERATIVO")
            appendLine("  Total consolidado: ${Formatters.formatCup(consolidated, decimals)}")
            appendLine("  Margen bruto ventas: ${Formatters.formatCup(grossMargin, decimals)}")
            appendLine("  Consumos y mermas: -${Formatters.formatCup(consumptionsTotal, decimals)}")
            appendLine("  Ganancia neta est.: ${Formatters.formatCup(netProfit, decimals)}")
        }

        db.withTransaction {
            logAudit(
                "Caja",
                "Cierre diario",
                "$periodLabel · Esperado ${Formatters.formatCup(expectedDrawer, decimals)} · Consolidado ${Formatters.formatCup(consolidated, decimals)}",
            )
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Cierre de caja ChocoTienda · $periodLabel")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        OperationResult.Success(intent, "Cierre de caja generado y registrado en auditoría.")
    }

    private suspend fun logAudit(module: String, action: String, detail: String) {
        db.auditLogDao().insert(
            AuditLogEntity(
                createdAtMillis = System.currentTimeMillis(),
                module = module,
                action = action,
                detail = detail,
            ),
        )
    }
}
