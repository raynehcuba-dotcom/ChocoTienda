package com.example.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettingsEntity
import com.example.data.AuditLogEntity
import com.example.data.BackupRecordEntity
import com.example.data.ChocoTiendaRepository
import com.example.data.ConsumptionEntity
import com.example.data.CsvEntity
import com.example.data.CsvImportSummary
import com.example.data.DraftRecipeIngredient
import com.example.data.DraftSaleLine
import com.example.data.FinishedProductEntity
import com.example.data.OperationResult
import com.example.data.ProductionBatchEntity
import com.example.data.PurchaseEntity
import com.example.data.RawMaterialEntity
import com.example.data.RecipeEntity
import com.example.data.RecipeIngredientEntity
import com.example.data.SaleEntity
import com.example.data.SaleLineEntity
import com.example.data.SupplierEntity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChocoUiState(
    val currentDestination: AppDestination = AppDestination.RESUMEN,
    val period: DashboardPeriod = DashboardPeriod.TODAY,
    val materials: List<RawMaterialEntity> = emptyList(),
    val suppliers: List<SupplierEntity> = emptyList(),
    val purchases: List<PurchaseEntity> = emptyList(),
    val products: List<FinishedProductEntity> = emptyList(),
    val recipes: List<RecipeEntity> = emptyList(),
    val recipeIngredients: List<RecipeIngredientEntity> = emptyList(),
    val batches: List<ProductionBatchEntity> = emptyList(),
    val consumptions: List<ConsumptionEntity> = emptyList(),
    val sales: List<SaleEntity> = emptyList(),
    val saleLines: List<SaleLineEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val backups: List<BackupRecordEntity> = emptyList(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val isReady: Boolean = false,
)

sealed interface UiEvent {
    data class Snackbar(val message: String, val isError: Boolean = false) : UiEvent
    data class ShareIntent(val intent: Intent) : UiEvent
    data object RestartApp : UiEvent
}

private data class CoreInventory(
    val materials: List<RawMaterialEntity>,
    val suppliers: List<SupplierEntity>,
    val purchases: List<PurchaseEntity>,
    val products: List<FinishedProductEntity>,
)

private data class WorkshopData(
    val recipes: List<RecipeEntity>,
    val recipeIngredients: List<RecipeIngredientEntity>,
    val batches: List<ProductionBatchEntity>,
    val consumptions: List<ConsumptionEntity>,
)

private data class CommerceAndSystem(
    val sales: List<SaleEntity>,
    val saleLines: List<SaleLineEntity>,
    val auditLogs: List<AuditLogEntity>,
    val backups: List<BackupRecordEntity>,
    val settings: AppSettingsEntity,
)

class ChocoTiendaViewModel(
    private val repository: ChocoTiendaRepository,
) : ViewModel() {

    private val _currentDestination = MutableStateFlow(AppDestination.RESUMEN)
    private val _period = MutableStateFlow(DashboardPeriod.TODAY)
    private val _isReady = MutableStateFlow(false)
    private val _backStack = mutableListOf<AppDestination>()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val canNavigateBack: Boolean get() = _backStack.isNotEmpty() || _currentDestination.value != AppDestination.RESUMEN

    private val coreInventoryFlow = combine(
        repository.rawMaterials,
        repository.suppliers,
        repository.purchases,
        repository.finishedProducts,
    ) { materials, suppliers, purchases, products ->
        CoreInventory(materials, suppliers, purchases, products)
    }

    private val workshopFlow = combine(
        repository.recipes,
        repository.recipeIngredients,
        repository.productionBatches,
        repository.consumptions,
    ) { recipes, ingredients, batches, consumptions ->
        WorkshopData(recipes, ingredients, batches, consumptions)
    }

    private val commerceFlow = combine(
        repository.sales,
        repository.saleLines,
        repository.auditLogs,
        repository.backups,
        repository.settings,
    ) { sales, saleLines, logs, backups, settings ->
        CommerceAndSystem(sales, saleLines, logs, backups, settings)
    }

    val uiState: StateFlow<ChocoUiState> = combine(
        _currentDestination,
        _period,
        coreInventoryFlow,
        workshopFlow,
        commerceFlow,
    ) { dest, period, inv, work, comm ->
        ChocoUiState(
            currentDestination = dest,
            period = period,
            materials = inv.materials,
            suppliers = inv.suppliers,
            purchases = inv.purchases,
            products = inv.products,
            recipes = work.recipes,
            recipeIngredients = work.recipeIngredients,
            batches = work.batches,
            consumptions = work.consumptions,
            sales = comm.sales,
            saleLines = comm.saleLines,
            auditLogs = comm.auditLogs,
            backups = comm.backups,
            settings = comm.settings,
            isReady = _isReady.value,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChocoUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureSeededAndDailyBackup()
            _isReady.value = true
        }
    }

    fun navigateTo(destination: AppDestination) {
        val current = _currentDestination.value
        if (current == destination) return
        if (destination == AppDestination.RESUMEN) {
            _backStack.clear()
        } else {
            _backStack.add(current)
        }
        _currentDestination.value = destination
    }

    fun navigateBack(): Boolean {
        return when {
            _backStack.isNotEmpty() -> {
                _currentDestination.value = _backStack.removeAt(_backStack.lastIndex)
                true
            }
            _currentDestination.value != AppDestination.RESUMEN -> {
                _currentDestination.value = AppDestination.RESUMEN
                true
            }
            else -> false
        }
    }

    fun selectPeriod(period: DashboardPeriod) {
        _period.value = period
    }

    // ---- Mutations ----
    fun addRawMaterial(name: String, code: String, unit: String, minStock: Double, onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.addRawMaterial(name, code, unit, minStock)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun updateRawMaterial(material: RawMaterialEntity, onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.updateRawMaterial(material)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun addSupplier(name: String, contact: String, phone: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.addSupplier(name, contact, phone)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun registerPurchase(
        supplierId: Long,
        materialId: Long,
        quantity: Double,
        totalAmount: Double,
        paymentChannel: String,
        dateMillis: Long,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            when (val res = repository.registerPurchase(supplierId, materialId, quantity, totalAmount, paymentChannel, dateMillis)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun saveRecipe(
        name: String,
        code: String,
        yieldUnits: Int,
        salePrice: Double,
        targetMarginPct: Double,
        packagingCostPerUnit: Double,
        laborCost: Double,
        overheadCost: Double,
        ingredients: List<DraftRecipeIngredient>,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            when (
                val res = repository.saveRecipe(
                    name, code, yieldUnits, salePrice, targetMarginPct, packagingCostPerUnit, laborCost, overheadCost, ingredients,
                )
            ) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun applyRecipePrice(recipeId: Long, newSalePrice: Double) {
        viewModelScope.launch {
            when (val res = repository.applyRecipePrice(recipeId, newSalePrice)) {
                is OperationResult.Success -> _events.tryEmit(UiEvent.Snackbar(res.message))
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun registerProductionBatch(
        recipeId: Long,
        batchCount: Int,
        actualYield: Int,
        selectedOptionalIngredientIds: Set<Long>,
        laborCost: Double,
        overheadCost: Double,
        responsible: String,
        notes: String,
        producedAtMillis: Long,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            when (
                val res = repository.registerProductionBatch(
                    recipeId, batchCount, actualYield, selectedOptionalIngredientIds, laborCost, overheadCost, responsible, notes, producedAtMillis,
                )
            ) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun cancelBatch(batchId: Long) {
        viewModelScope.launch {
            when (val res = repository.cancelBatch(batchId)) {
                is OperationResult.Success -> _events.tryEmit(UiEvent.Snackbar(res.message))
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun updateFinishedProduct(id: Long, name: String, code: String, salePrice: Double, active: Boolean, onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.updateFinishedProduct(id, name, code, salePrice, active)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun saveProductPhoto(productId: Long, uri: Uri, onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.saveProductPhoto(productId, uri)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess(res.data)
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun clearProductPhoto(productId: Long, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.clearProductPhoto(productId)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun registerConsumption(
        itemType: String,
        itemId: Long,
        reason: String,
        quantity: Double,
        notes: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            when (val res = repository.registerConsumption(itemType, itemId, reason, quantity, notes)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun cancelConsumption(consumptionId: Long, reason: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.cancelConsumption(consumptionId, reason)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun registerSale(
        lines: List<DraftSaleLine>,
        tip: Double,
        paymentChannel: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            when (val res = repository.registerSale(lines, tip, paymentChannel)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun cancelSale(saleId: Long) {
        viewModelScope.launch {
            when (val res = repository.cancelSale(saleId)) {
                is OperationResult.Success -> _events.tryEmit(UiEvent.Snackbar(res.message))
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun saveSettings(decimals: Int, allowDiscounts: Boolean) {
        viewModelScope.launch {
            when (val res = repository.saveSettings(decimals, allowDiscounts)) {
                is OperationResult.Success -> _events.tryEmit(UiEvent.Snackbar(res.message))
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun createBackupNow() {
        viewModelScope.launch {
            when (val res = repository.createLocalBackup(isAuto = false)) {
                is OperationResult.Success -> _events.tryEmit(UiEvent.Snackbar(res.message))
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun shareBackup(fileName: String) {
        val intent = repository.shareLatestBackup(fileName)
        if (intent != null) {
            _events.tryEmit(UiEvent.ShareIntent(intent))
        } else {
            _events.tryEmit(UiEvent.Snackbar("No se encontró el archivo de respaldo.", isError = true))
        }
    }

    fun exportCsv(entity: CsvEntity) {
        viewModelScope.launch {
            when (val res = repository.exportCsvAndShareIntent(entity)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    _events.tryEmit(UiEvent.ShareIntent(res.data))
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun clearAllData(onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.clearAllDataWithBackup()) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onSuccess()
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            when (val res = repository.loadDemoData()) {
                is OperationResult.Success -> _events.tryEmit(UiEvent.Snackbar(res.message))
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun importCsv(entity: CsvEntity, csvText: String, onDone: (CsvImportSummary) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.importCsvData(entity, csvText)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    onDone(res.data)
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun restoreLocalBackup(fileName: String) {
        viewModelScope.launch {
            when (val res = repository.restoreBackupFromLocalFile(fileName)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    _events.tryEmit(UiEvent.RestartApp)
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun restoreExternalBackup(uri: Uri) {
        viewModelScope.launch {
            when (val res = repository.restoreBackupFromUri(uri)) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    _events.tryEmit(UiEvent.RestartApp)
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    fun shareDailyCashClose(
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
    ) {
        viewModelScope.launch {
            when (
                val res = repository.createAndShareCashClose(
                    periodLabel = periodLabel,
                    activeSalesCount = activeSalesCount,
                    cancelledSalesCount = cancelledSalesCount,
                    cashSalesTotal = cashSalesTotal,
                    cashTips = cashTips,
                    cashPurchases = cashPurchases,
                    transferSalesTotal = transferSalesTotal,
                    transferTips = transferTips,
                    discountsTotal = discountsTotal,
                    consumptionsTotal = consumptionsTotal,
                    grossMargin = grossMargin,
                    openingFloat = openingFloat,
                    countedCash = countedCash,
                    decimals = decimals,
                )
            ) {
                is OperationResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    _events.tryEmit(UiEvent.ShareIntent(res.data))
                }
                is OperationResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message, isError = true))
            }
        }
    }

    class Factory(private val repository: ChocoTiendaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChocoTiendaViewModel(repository) as T
        }
    }
}
