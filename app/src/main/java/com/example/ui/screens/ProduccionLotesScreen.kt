package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.ProductionBatchEntity
import com.example.data.RecordStatus
import com.example.ui.components.AtelierCard
import com.example.ui.components.AtelierDropdown
import com.example.ui.components.AtelierFilterChipRow
import com.example.ui.components.AtelierSearchField
import com.example.ui.components.AtelierTextField
import com.example.ui.components.BadgeTone
import com.example.ui.components.CaramelPrimaryButton
import com.example.ui.components.CountBadge
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.EspressoHighlightCard
import com.example.ui.components.ImpactConfirmationDialog
import com.example.ui.components.ImpactRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.ChocoUiState
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.chocoColors

private enum class BatchListFilter(val label: String) {
    ALL("Todos"),
    ACTIVE("Activos"),
    TODAY("Hoy"),
    CANCELLED("Anulados"),
}

@Composable
fun ProduccionLotesScreen(
    state: ChocoUiState,
    isWide: Boolean,
    onConfirmProduction: (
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
    ) -> Unit,
    onCancelBatch: (Long) -> Unit,
) {
    val dec = state.settings.decimals
    var selectedRecipeId by remember { mutableStateOf<Long?>(null) }
    var batchCountText by remember { mutableStateOf("1") }
    var actualYieldText by remember { mutableStateOf("") }
    var laborText by remember { mutableStateOf("") }
    var overheadText by remember { mutableStateOf("") }
    var responsible by remember { mutableStateOf("Elena Morales") }
    var notes by remember { mutableStateOf("") }
    var selectedOptionals by remember { mutableStateOf(setOf<Long>()) }
    var pendingCancelBatch by remember { mutableStateOf<ProductionBatchEntity?>(null) }

    LaunchedEffect(state.recipes) {
        if (selectedRecipeId == null && state.recipes.isNotEmpty()) {
            selectedRecipeId = state.recipes.first().id
        }
    }

    val selectedRecipe = state.recipes.firstOrNull { it.id == selectedRecipeId }
    val recipeIngredients = remember(state.recipeIngredients, selectedRecipeId) {
        state.recipeIngredients.filter { it.recipeId == selectedRecipeId }
    }
    val requiredIngredients = recipeIngredients.filter { !it.isOptional }
    val optionalIngredients = recipeIngredients.filter { it.isOptional }
    val materialsMap = remember(state.materials) { state.materials.associateBy { it.id } }

    val batchCount = (batchCountText.toIntOrNull() ?: 1).coerceAtLeast(1)
    val expectedYield = (selectedRecipe?.yieldUnits ?: 1) * batchCount
    val actualYield = actualYieldText.toIntOrNull()?.takeIf { it > 0 } ?: expectedYield
    val laborVal = laborText.toDoubleOrNull() ?: ((selectedRecipe?.laborCost ?: 0.0) * batchCount)
    val overheadVal = overheadText.toDoubleOrNull() ?: ((selectedRecipe?.overheadCost ?: 0.0) * batchCount)
    val packagingVal = (selectedRecipe?.packagingCostPerUnit ?: 0.0) * actualYield

    val requiredCost = requiredIngredients.sumOf { (materialsMap[it.materialId]?.avgCost ?: 0.0) * it.quantity * batchCount }
    val optionalCost = optionalIngredients.filter { it.id in selectedOptionals }.sumOf {
        (materialsMap[it.materialId]?.avgCost ?: 0.0) * it.quantity * batchCount
    }
    val totalProjectedCost = requiredCost + optionalCost + laborVal + overheadVal + packagingVal
    val unitProjectedCost = if (actualYield > 0) totalProjectedCost / actualYield else 0.0
    val nextBatchNum = (state.batches.maxOfOrNull { it.batchNumber } ?: 0) + 1
    var batchSearch by remember { mutableStateOf("") }
    var batchFilter by remember { mutableStateOf(BatchListFilter.ALL) }
    val startOfToday = remember { Formatters.startOfTodayMillis() }
    val filteredBatches = remember(state.batches, batchSearch, batchFilter, startOfToday) {
        val q = batchSearch.trim().lowercase()
        state.batches.filter { b ->
            val matchQ = q.isEmpty() ||
                b.productName.lowercase().contains(q) ||
                b.productCode.lowercase().contains(q) ||
                b.responsible.lowercase().contains(q) ||
                b.batchNumber.toString().contains(q)
            val matchF = when (batchFilter) {
                BatchListFilter.ALL -> true
                BatchListFilter.ACTIVE -> b.status == RecordStatus.ACTIVA
                BatchListFilter.TODAY -> b.producedAtMillis >= startOfToday
                BatchListFilter.CANCELLED -> b.status == RecordStatus.ANULADA
            }
            matchQ && matchF
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Al registrar un lote, se descuentan los ingredientes y se actualiza el inventario de productos terminados.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            val formCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Elaboración",
                        title = "Registrar lote producido",
                        trailing = { Text("LOTE #$nextBatchNum", style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    )
                    AtelierDropdown(
                        label = "Receta",
                        selectedText = selectedRecipe?.let { "${it.name} (${it.code} · ${it.yieldUnits} u)" }.orEmpty(),
                        options = state.recipes,
                        optionLabel = { "${it.name} (${it.code} · ${it.yieldUnits} u)" },
                        onOptionSelected = {
                            selectedRecipeId = it.id
                            selectedOptionals = emptySet()
                            actualYieldText = ""
                            laborText = ""
                            overheadText = ""
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierTextField(
                            label = "Cantidad de lotes",
                            value = batchCountText,
                            onValueChange = { batchCountText = it },
                            isNumeric = true,
                            modifier = Modifier.weight(1f),
                        )
                        AtelierTextField(
                            label = "Unidades obtenidas",
                            value = actualYieldText,
                            onValueChange = { actualYieldText = it },
                            placeholder = "$expectedYield (previsto)",
                            isNumeric = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (optionalIngredients.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "INGREDIENTES OPCIONALES DE LA RECETA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                optionalIngredients.forEach { ing ->
                                    val checked = ing.id in selectedOptionals
                                    val extraCost = (materialsMap[ing.materialId]?.avgCost ?: 0.0) * ing.quantity * batchCount
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable {
                                                selectedOptionals = if (checked) selectedOptionals - ing.id else selectedOptionals + ing.id
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = {
                                                    selectedOptionals = if (it) selectedOptionals + ing.id else selectedOptionals - ing.id
                                                },
                                                colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary),
                                            )
                                            Text(
                                                "${ing.materialName} (${Formatters.formatQuantity(ing.quantity * batchCount, ing.unit)})",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                        Text("+${Formatters.formatCup(extraCost, dec)}", style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierTextField(
                            label = "Mano de obra real",
                            value = laborText,
                            onValueChange = { laborText = it },
                            placeholder = Formatters.formatCup(laborVal, dec, ""),
                            isNumeric = true,
                            modifier = Modifier.weight(1f),
                        )
                        AtelierTextField(
                            label = "Indirectos (CUP)",
                            value = overheadText,
                            onValueChange = { overheadText = it },
                            placeholder = Formatters.formatCup(overheadVal, dec, ""),
                            isNumeric = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AtelierTextField(
                        label = "Responsable",
                        value = responsible,
                        onValueChange = { responsible = it },
                    )
                    AtelierTextField(
                        label = "Notas del lote",
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = "Templado a 31°C, lote especial",
                    )

                    // Dark Espresso Estimation Feature Block
                    EspressoHighlightCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("ESTIMACIÓN PREVIA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                                Text("Insumos y costo del lote", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Text("$actualYield u", style = MonoTextStyle, color = MaterialTheme.chocoColors.accentBright)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        requiredIngredients.forEach { ing ->
                            val cost = (materialsMap[ing.materialId]?.avgCost ?: 0.0) * ing.quantity * batchCount
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${ing.materialName} (${Formatters.formatQuantity(ing.quantity * batchCount, ing.unit)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(Formatters.formatCup(cost, dec), style = MonoTextStyle, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Mano de obra + indirectos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(Formatters.formatCup(laborVal + overheadVal, dec), style = MonoTextStyle, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("COSTO TOTAL PROYECTADO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                                Text(Formatters.formatCup(totalProjectedCost, dec), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("COSTO / UNIDAD", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                                Text(Formatters.formatCup(unitProjectedCost, dec), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.chocoColors.accentBright)
                            }
                        }
                    }

                    CaramelPrimaryButton(
                        text = "Confirmar producción",
                        onClick = {
                            val rId = selectedRecipe?.id ?: return@CaramelPrimaryButton
                            onConfirmProduction(
                                rId,
                                batchCount,
                                actualYield,
                                selectedOptionals,
                                laborVal,
                                overheadVal,
                                responsible,
                                notes,
                                System.currentTimeMillis(),
                            ) {
                                notes = ""
                                actualYieldText = ""
                                batchCountText = "1"
                                selectedOptionals = emptySet()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "confirm_production_button",
                    )
                }
            }

            val batchesCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Trazabilidad",
                        title = "Lotes recientes",
                        trailing = { CountBadge(filteredBatches.size) },
                    )
                    AtelierSearchField(
                        value = batchSearch,
                        onValueChange = { batchSearch = it },
                        placeholder = "Buscar lote, producto o responsable...",
                        testTag = "batch_search_input",
                    )
                    AtelierFilterChipRow(
                        items = BatchListFilter.entries,
                        selected = batchFilter,
                        label = { it.label },
                        onSelect = { batchFilter = it },
                    )
                    if (filteredBatches.isEmpty()) {
                        EmptyLedgerState("Sin lotes con ese filtro.")
                    } else {
                        Column {
                            filteredBatches.forEachIndexed { idx, batch ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                val (statusText, tone) = when (batch.status) {
                                    RecordStatus.ACTIVA -> "Activo" to BadgeTone.SUCCESS
                                    RecordStatus.CON_VENTAS -> "Con ventas" to BadgeTone.WARNING
                                    else -> "Anulado" to BadgeTone.ERROR
                                }
                                val isCancelled = batch.status == RecordStatus.ANULADA
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .alpha(if (isCancelled) 0.62f else 1f)
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "${Formatters.formatShortDateTime(batch.producedAtMillis)} · Lote #${batch.batchNumber}",
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            batch.productName,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            "${batch.actualYield} u · ${Formatters.formatCup(batch.totalCost, dec)} (${Formatters.formatCup(batch.unitCost, dec)}/u) · ${batch.responsible}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        StatusPill(statusText, tone)
                                        if (batch.status == RecordStatus.ACTIVA) {
                                            Text(
                                                text = "Anular",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { pendingCancelBatch = batch }
                                                    .padding(horizontal = 12.dp, vertical = 14.dp)
                                                    .testTag("cancel_batch_${batch.id}"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    formCard(Modifier.weight(1f))
                    batchesCard(Modifier.weight(1.25f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    formCard(Modifier)
                    batchesCard(Modifier)
                }
            }
        }
    }

    pendingCancelBatch?.let { batch ->
        val restoredCount = if (batch.ingredientsJson.isNotBlank()) {
            batch.ingredientsJson.split(",").count { it.contains(":") }
        } else 0
        ImpactConfirmationDialog(
            kicker = "Producción · Lote #${batch.batchNumber}",
            title = "Anular lote",
            description = "El lote quedará marcado como anulado en la trazabilidad y se revertirá el movimiento de inventario.",
            impactRows = listOf(
                ImpactRow("Producto", batch.productName, BadgeTone.NEUTRAL),
                ImpactRow("Unidades retiradas", "-${batch.actualYield} u", BadgeTone.ERROR),
                ImpactRow("Insumos devueltos", "$restoredCount ingrediente(s)", BadgeTone.SUCCESS),
                ImpactRow("Costo revertido", Formatters.formatCup(batch.totalCost, dec), BadgeTone.WARNING),
            ),
            confirmLabel = "Anular lote",
            onConfirm = {
                val id = batch.id
                pendingCancelBatch = null
                onCancelBatch(id)
            },
            onDismiss = { pendingCancelBatch = null },
        )
    }
}
