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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DraftRecipeIngredient
import com.example.data.Formatters
import com.example.data.RawMaterialEntity
import com.example.data.RecipeEntity
import com.example.data.RecordStatus
import com.example.ui.components.AtelierCard
import com.example.ui.components.AtelierDropdown
import com.example.ui.components.AtelierFilterChipRow
import com.example.ui.components.AtelierSearchField
import com.example.ui.components.AtelierSecondaryButton
import com.example.ui.components.AtelierTextField
import com.example.ui.components.BadgeTone
import com.example.ui.components.CaramelPrimaryButton
import com.example.ui.components.CountBadge
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.EspressoHighlightCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.ChocoUiState
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.chocoColors

private enum class RecipeFilter(val label: String) {
    ALL("Todas"),
    ALERT("Con alerta"),
    LOW_MARGIN("Margen bajo"),
    OPTIMAL("Óptimas"),
}

private data class RecipeCostAnalysis(
    val recipe: RecipeEntity,
    val realUnitCost: Double,
    val lastBatchUnitCost: Double?,
    val costDeltaPct: Double?,
    val realMarginPct: Double,
    val suggestedPrice: Double,
    val hasCostIncrease: Boolean,
    val isBelowTargetMargin: Boolean,
) {
    val hasAlert: Boolean get() = hasCostIncrease || isBelowTargetMargin
    val needsPriceUpdate: Boolean get() = suggestedPrice > recipe.salePrice + 0.5
}

@Composable
fun RecetasCostosScreen(
    state: ChocoUiState,
    isWide: Boolean,
    onSaveRecipe: (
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
    ) -> Unit,
    onApplyRecipePrice: (recipeId: Long, newSalePrice: Double) -> Unit,
) {
    val dec = state.settings.decimals
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("PT-009") }
    var yieldText by remember { mutableStateOf("24") }
    var priceText by remember { mutableStateOf("180") }
    var marginText by remember { mutableStateOf("35") }
    var packagingText by remember { mutableStateOf("12") }
    var laborText by remember { mutableStateOf("320") }
    var overheadText by remember { mutableStateOf("150") }
    var search by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(RecipeFilter.ALL) }

    val draftIngredients = remember { mutableStateListOf<DraftRecipeIngredient>() }
    var showAddIngredientDialog by remember { mutableStateOf(false) }

    val materialsMap = remember(state.materials) { state.materials.associateBy { it.id } }

    val yieldVal = (yieldText.toIntOrNull() ?: 1).coerceAtLeast(1)
    val packagingVal = packagingText.toDoubleOrNull() ?: 0.0
    val laborVal = laborText.toDoubleOrNull() ?: 0.0
    val overheadVal = overheadText.toDoubleOrNull() ?: 0.0
    val targetMargin = (marginText.toDoubleOrNull() ?: 30.0).coerceIn(0.0, 95.0)

    val ingCost = draftIngredients.filter { !it.isOptional }.sumOf { ing ->
        (materialsMap[ing.materialId]?.avgCost ?: 0.0) * ing.quantity
    }
    val estTotalBatchCost = ingCost + (packagingVal * yieldVal) + laborVal + overheadVal
    val estUnitCost = estTotalBatchCost / yieldVal
    val suggestedPrice = if (targetMargin < 99.0) estUnitCost / (1.0 - targetMargin / 100.0) else estUnitCost

    val analyses = remember(state.recipes, state.recipeIngredients, materialsMap, state.batches) {
        state.recipes.map { rec ->
            val recIngs = state.recipeIngredients.filter { it.recipeId == rec.id && !it.isOptional }
            val matCost = recIngs.sumOf { (materialsMap[it.materialId]?.avgCost ?: 0.0) * it.quantity }
            val realUnitCost = (matCost + (rec.packagingCostPerUnit * rec.yieldUnits) + rec.laborCost + rec.overheadCost) /
                rec.yieldUnits.coerceAtLeast(1)

            val lastBatch = state.batches
                .filter { it.status != RecordStatus.ANULADA && (it.recipeId == rec.id || it.productCode == rec.code) }
                .maxByOrNull { it.producedAtMillis }
            val lastBatchCost = lastBatch?.unitCost?.takeIf { it > 0.0 }
            val deltaPct = lastBatchCost?.let { ((realUnitCost - it) / it) * 100.0 }
            val hasCostIncrease = deltaPct != null && deltaPct > 1.0

            val realMarginPct = if (rec.salePrice > 0) ((rec.salePrice - realUnitCost) / rec.salePrice) * 100.0 else 0.0
            val recSuggestedPrice = if (rec.targetMarginPct < 99.0) {
                realUnitCost / (1.0 - rec.targetMarginPct.coerceIn(0.0, 95.0) / 100.0)
            } else {
                realUnitCost
            }
            val isBelowTargetMargin = realMarginPct + 0.5 < rec.targetMarginPct

            RecipeCostAnalysis(
                recipe = rec,
                realUnitCost = realUnitCost,
                lastBatchUnitCost = lastBatchCost,
                costDeltaPct = deltaPct,
                realMarginPct = realMarginPct,
                suggestedPrice = recSuggestedPrice,
                hasCostIncrease = hasCostIncrease,
                isBelowTargetMargin = isBelowTargetMargin,
            )
        }
    }

    val alertCount = remember(analyses) { analyses.count { it.hasAlert } }
    val lowMarginCount = remember(analyses) { analyses.count { it.isBelowTargetMargin } }
    val optimalCount = remember(analyses) { analyses.count { !it.hasAlert } }

    val filteredAnalyses = remember(analyses, search, activeFilter) {
        val q = search.trim().lowercase()
        analyses.filter { a ->
            val matchQ = q.isEmpty() || a.recipe.name.lowercase().contains(q) || a.recipe.code.lowercase().contains(q)
            val matchF = when (activeFilter) {
                RecipeFilter.ALL -> true
                RecipeFilter.ALERT -> a.hasAlert
                RecipeFilter.LOW_MARGIN -> a.isBelowTargetMargin
                RecipeFilter.OPTIMAL -> !a.hasAlert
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
                text = "Define el rendimiento por lote, los ingredientes y compara el costo real actual contra el último lote producido y tu margen objetivo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (alertCount > 0) {
            item {
                Surface(
                    color = MaterialTheme.chocoColors.warningContainer,
                    border = BorderStroke(1.dp, MaterialTheme.chocoColors.warning),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { activeFilter = RecipeFilter.ALERT }
                        .testTag("recipe_cost_alert_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Alerta de costos en recetas",
                            tint = MaterialTheme.chocoColors.onWarningContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "$alertCount receta(s) con alerta de costo o margen",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.chocoColors.onWarningContainer,
                            )
                            Text(
                                text = "Toca para revisar el costo real actual y aplicar el precio sugerido en un paso.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.chocoColors.onWarningContainer,
                            )
                        }
                    }
                }
            }
        }

        item {
            val formCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Escandallo",
                        title = "Nueva receta / producto",
                        trailing = { Text(code.uppercase(), style = MonoTextStyle, color = MaterialTheme.colorScheme.secondary) },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierTextField(
                            label = "Nombre del producto",
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "Bombón de café",
                            modifier = Modifier.weight(1.7f),
                            testTag = "recipe_name_input",
                        )
                        AtelierTextField(
                            label = "Código",
                            value = code,
                            onValueChange = { code = it },
                            isMono = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AtelierTextField("Rendimiento", yieldText, { yieldText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                        AtelierTextField("Precio (CUP)", priceText, { priceText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                        AtelierTextField("Margen (%)", marginText, { marginText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("INGREDIENTES POR LOTE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { showAddIngredientDialog = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Añadir ingrediente", tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(16.dp))
                                Text("Añadir", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }

                    if (draftIngredients.isEmpty()) {
                        EmptyLedgerState("Añade ingredientes desde el almacén para calcular el costo.")
                    } else {
                        Surface(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Column {
                                draftIngredients.forEachIndexed { idx, ing ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ing.materialName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            if (ing.isOptional) {
                                                Text("Opcional", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                        }
                                        Text(
                                            Formatters.formatQuantity(ing.quantity, ing.unit),
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        IconButton(onClick = { draftIngredients.removeAt(idx) }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Quitar ingrediente", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text("COSTOS ADICIONALES (CUP)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AtelierTextField("Envase / u.", packagingText, { packagingText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                        AtelierTextField("Mano obra", laborText, { laborText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                        AtelierTextField("Indirectos", overheadText, { overheadText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                    }

                    EspressoHighlightCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text("COSTO UNITARIO EST.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                                Text(Formatters.formatCup(estUnitCost, dec), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("SUGERIDO (${targetMargin.toInt()}%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.surfaceVariant)
                                Text(Formatters.formatCup(suggestedPrice, dec), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.chocoColors.accentBright)
                            }
                        }
                    }

                    CaramelPrimaryButton(
                        text = "Guardar receta",
                        onClick = {
                            onSaveRecipe(
                                name,
                                code,
                                yieldVal,
                                priceText.toDoubleOrNull() ?: suggestedPrice,
                                targetMargin,
                                packagingVal,
                                laborVal,
                                overheadVal,
                                draftIngredients.toList(),
                            ) {
                                name = ""
                                code = "PT-${(state.recipes.size + 10).toString().padStart(3, '0')}"
                                draftIngredients.clear()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "save_recipe_button",
                    )
                }
            }

            val catalogCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Catálogo y monitoreo",
                        title = "Costo real vs. precio",
                        trailing = { CountBadge(filteredAnalyses.size) },
                    )
                    AtelierSearchField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = "Buscar receta por nombre o código...",
                        testTag = "recipe_search_input",
                    )
                    AtelierFilterChipRow(
                        items = RecipeFilter.entries,
                        selected = activeFilter,
                        label = { it.label },
                        onSelect = { activeFilter = it },
                        countFor = { f ->
                            when (f) {
                                RecipeFilter.ALL -> analyses.size
                                RecipeFilter.ALERT -> alertCount
                                RecipeFilter.LOW_MARGIN -> lowMarginCount
                                RecipeFilter.OPTIMAL -> optimalCount
                            }
                        },
                    )
                    if (filteredAnalyses.isEmpty()) {
                        EmptyLedgerState("No hay recetas que coincidan con ese filtro.")
                    } else {
                        Column {
                            filteredAnalyses.forEachIndexed { idx, a ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                val rec = a.recipe
                                val marginTone = when {
                                    a.isBelowTargetMargin -> BadgeTone.ERROR
                                    a.hasCostIncrease -> BadgeTone.WARNING
                                    else -> BadgeTone.SUCCESS
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("${rec.code} · ${rec.yieldUnits} u", style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                if (a.costDeltaPct != null && kotlin.math.abs(a.costDeltaPct) >= 1.0) {
                                                    val sign = if (a.costDeltaPct > 0) "+" else ""
                                                    StatusPill(
                                                        text = "$sign${Formatters.formatPercent(a.costDeltaPct)} vs lote",
                                                        tone = if (a.costDeltaPct > 0) BadgeTone.WARNING else BadgeTone.SUCCESS,
                                                    )
                                                }
                                            }
                                            Text(rec.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        StatusPill("Margen ${Formatters.formatPercent(a.realMarginPct)}", marginTone)
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "Costo real: ${Formatters.formatCup(a.realUnitCost, dec)}" +
                                                    (a.lastBatchUnitCost?.let { " · Últ. lote: ${Formatters.formatCup(it, dec)}" } ?: ""),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                "Precio actual: ${Formatters.formatCup(rec.salePrice, dec)} · Meta: ${rec.targetMarginPct.toInt()}% (Sug. ${Formatters.formatCup(a.suggestedPrice, dec)})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (a.needsPriceUpdate) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    if (a.needsPriceUpdate) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clickable { onApplyRecipePrice(rec.id, a.suggestedPrice) }
                                                .testTag("apply_price_${rec.id}"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.TrendingUp,
                                                    contentDescription = "Aplicar precio sugerido",
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = "Aplicar sugerido (${Formatters.formatCup(a.suggestedPrice, dec)})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = "El costo real se recalcula automáticamente con el costo promedio ponderado de cada insumo tras registrar compras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    formCard(Modifier.weight(1f))
                    catalogCard(Modifier.weight(1.3f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    formCard(Modifier)
                    catalogCard(Modifier)
                }
            }
        }
    }

    if (showAddIngredientDialog && state.materials.isNotEmpty()) {
        AddIngredientDialog(
            materials = state.materials,
            onDismiss = { showAddIngredientDialog = false },
            onAdd = { ing ->
                draftIngredients.add(ing)
                showAddIngredientDialog = false
            },
        )
    }
}

@Composable
private fun AddIngredientDialog(
    materials: List<RawMaterialEntity>,
    onDismiss: () -> Unit,
    onAdd: (DraftRecipeIngredient) -> Unit,
) {
    var selected by remember { mutableStateOf(materials.first()) }
    var qtyText by remember { mutableStateOf("100") }
    var isOptional by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        title = { Text("AÑADIR INGREDIENTE", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AtelierDropdown(
                    label = "Materia prima",
                    selectedText = "${selected.name} (${selected.unit})",
                    options = materials,
                    optionLabel = { "${it.name} (${it.unit})" },
                    onOptionSelected = { selected = it },
                )
                AtelierTextField(
                    label = "Cantidad (${selected.unit})",
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    isNumeric = true,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { isOptional = !isOptional },
                ) {
                    Checkbox(
                        checked = isOptional,
                        onCheckedChange = { isOptional = it },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary),
                    )
                    Text("Ingrediente opcional al producir lote", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            CaramelPrimaryButton(
                text = "Añadir",
                onClick = {
                    val qty = qtyText.toDoubleOrNull() ?: 0.0
                    if (qty > 0) {
                        onAdd(DraftRecipeIngredient(selected.id, selected.name, selected.unit, qty, isOptional))
                    }
                },
            )
        },
        dismissButton = {
            AtelierSecondaryButton(text = "Cancelar", onClick = onDismiss)
        },
    )
}
