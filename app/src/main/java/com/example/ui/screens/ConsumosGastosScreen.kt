package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.data.ConsumptionEntity
import com.example.data.ConsumptionItemType
import com.example.data.ConsumptionReason
import com.example.data.Formatters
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
import com.example.ui.components.ImpactConfirmationDialog
import com.example.ui.components.ImpactRow
import com.example.ui.components.RatioProgressBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.ChocoUiState
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.chocoColors

private enum class ConsumptionListFilter(val label: String) {
    ALL("Todos"),
    MERMA("Merma"),
    PERSONAL("Personal"),
    CANCELLED("Anulados"),
}

@Composable
fun ConsumosGastosScreen(
    state: ChocoUiState,
    isWide: Boolean,
    onRegisterConsumption: (itemType: String, itemId: Long, reason: String, quantity: Double, notes: String, onSuccess: () -> Unit) -> Unit,
    onCancelConsumption: (consumptionId: Long, reason: String, onSuccess: () -> Unit) -> Unit,
) {
    val dec = state.settings.decimals
    var itemType by remember { mutableStateOf(ConsumptionItemType.MATERIAL) }
    var selectedItemId by remember { mutableStateOf<Long?>(null) }
    var reason by remember { mutableStateOf(ConsumptionReason.MERMA) }
    var qtyText by remember { mutableStateOf("120") }
    var notes by remember { mutableStateOf("") }
    var pendingCancel by remember { mutableStateOf<ConsumptionEntity?>(null) }

    val availableItems: List<Triple<Long, String, Pair<Double, Double>>> = remember(itemType, state.materials, state.products) {
        if (itemType == ConsumptionItemType.MATERIAL) {
            state.materials.map { Triple(it.id, "${it.name} (${Formatters.formatQuantity(it.stock, it.unit)})", it.stock to it.avgCost) }
        } else {
            state.products.map { Triple(it.id, "${it.name} (${it.stock.toInt()} u)", it.stock to it.avgCost) }
        }
    }

    val activeItem = availableItems.firstOrNull { it.first == selectedItemId } ?: availableItems.firstOrNull()
    val qtyVal = qtyText.toDoubleOrNull() ?: 0.0
    val unitCost = activeItem?.third?.second ?: 0.0
    val calculatedCost = qtyVal * unitCost

    val activeConsumptions = remember(state.consumptions) {
        state.consumptions.filter { it.status == RecordStatus.ACTIVA }
    }
    val monthTotal = remember(activeConsumptions) { activeConsumptions.sumOf { it.totalCost } }
    val mermaTotal = remember(activeConsumptions) {
        activeConsumptions.filter { it.reason == ConsumptionReason.MERMA }.sumOf { it.totalCost }
    }
    val totalActiveSales = remember(state.sales) {
        state.sales.filter { it.status == RecordStatus.ACTIVA }.sumOf { it.total }
    }
    val mermaShare = if (monthTotal > 0.0) (mermaTotal / monthTotal).toFloat() else 0f
    val shrinkVsSales = if (totalActiveSales > 0.0) (monthTotal / totalActiveSales).toFloat() else 0f
    var consumptionSearch by remember { mutableStateOf("") }
    var consumptionFilter by remember { mutableStateOf(ConsumptionListFilter.ALL) }
    val filteredConsumptions = remember(state.consumptions, consumptionSearch, consumptionFilter) {
        val q = consumptionSearch.trim().lowercase()
        state.consumptions.filter { c ->
            val matchQ = q.isEmpty() ||
                c.itemName.lowercase().contains(q) ||
                c.notes.lowercase().contains(q)
            val matchF = when (consumptionFilter) {
                ConsumptionListFilter.ALL -> true
                ConsumptionListFilter.MERMA -> c.status == RecordStatus.ACTIVA && c.reason == ConsumptionReason.MERMA
                ConsumptionListFilter.PERSONAL -> c.status == RecordStatus.ACTIVA && c.reason == ConsumptionReason.CONSUMO_PERSONAL
                ConsumptionListFilter.CANCELLED -> c.status == RecordStatus.ANULADA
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Registra mermas o consumo personal. El gasto se calcula con el costo promedio.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = Formatters.formatCup(monthTotal, dec),
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }

        // Visual Merma / Consumption Indicators
        item {
            AtelierCard(contentPadding = PaddingValues(16.dp)) {
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        RatioProgressBar(
                            label = "Merma sobre total de consumos (${Formatters.formatCup(mermaTotal, dec)})",
                            valueLabel = Formatters.formatPercent(mermaShare * 100.0),
                            ratio = mermaShare,
                            tone = if (mermaShare > 0.6f) BadgeTone.WARNING else BadgeTone.SECONDARY,
                            modifier = Modifier.weight(1f),
                        )
                        RatioProgressBar(
                            label = "Impacto de gastos frente a ventas",
                            valueLabel = Formatters.formatPercent(shrinkVsSales * 100.0),
                            ratio = shrinkVsSales,
                            tone = when {
                                shrinkVsSales > 0.12f -> BadgeTone.ERROR
                                shrinkVsSales > 0.06f -> BadgeTone.WARNING
                                else -> BadgeTone.SUCCESS
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RatioProgressBar(
                            label = "Merma sobre total de consumos (${Formatters.formatCup(mermaTotal, dec)})",
                            valueLabel = Formatters.formatPercent(mermaShare * 100.0),
                            ratio = mermaShare,
                            tone = if (mermaShare > 0.6f) BadgeTone.WARNING else BadgeTone.SECONDARY,
                        )
                        RatioProgressBar(
                            label = "Impacto de gastos frente a ventas",
                            valueLabel = Formatters.formatPercent(shrinkVsSales * 100.0),
                            ratio = shrinkVsSales,
                            tone = when {
                                shrinkVsSales > 0.12f -> BadgeTone.ERROR
                                shrinkVsSales > 0.06f -> BadgeTone.WARNING
                                else -> BadgeTone.SUCCESS
                            },
                        )
                    }
                }
            }
        }

        item {
            val formCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Salida de stock",
                        title = "Registrar consumo",
                        trailing = { Text("NUEVO", style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    )
                    AtelierDropdown(
                        label = "Tipo de artículo",
                        selectedText = if (itemType == ConsumptionItemType.MATERIAL) "Materia prima" else "Producto terminado",
                        options = listOf(ConsumptionItemType.MATERIAL, ConsumptionItemType.PRODUCT),
                        optionLabel = { if (it == ConsumptionItemType.MATERIAL) "Materia prima" else "Producto terminado" },
                        onOptionSelected = {
                            itemType = it
                            selectedItemId = null
                        },
                    )
                    AtelierDropdown(
                        label = "Artículo",
                        selectedText = activeItem?.second.orEmpty(),
                        options = availableItems,
                        optionLabel = { it.second },
                        onOptionSelected = { selectedItemId = it.first },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierDropdown(
                            label = "Motivo",
                            selectedText = if (reason == ConsumptionReason.MERMA) "Merma" else "Consumo personal",
                            options = listOf(ConsumptionReason.MERMA, ConsumptionReason.CONSUMO_PERSONAL),
                            optionLabel = { if (it == ConsumptionReason.MERMA) "Merma" else "Consumo personal" },
                            onOptionSelected = { reason = it },
                            modifier = Modifier.weight(1f),
                        )
                        AtelierTextField(
                            label = "Cantidad",
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            isNumeric = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AtelierTextField(
                        label = "Nota (opcional)",
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = "Prueba de templado en nuevo molde",
                    )
                    EspressoHighlightCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("GASTO CALCULADO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                                Text("Al costo promedio vigente", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.surfaceVariant)
                            }
                            Text(
                                Formatters.formatCup(calculatedCost, dec),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.chocoColors.accentBright,
                            )
                        }
                    }
                    CaramelPrimaryButton(
                        text = "Registrar gasto",
                        onClick = {
                            val id = activeItem?.first ?: return@CaramelPrimaryButton
                            onRegisterConsumption(itemType, id, reason, qtyVal, notes) {
                                qtyText = ""
                                notes = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "register_consumption_button",
                    )
                }
            }

            val historyCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Trazabilidad",
                        title = "Consumos recientes",
                        trailing = { CountBadge(filteredConsumptions.size) },
                    )
                    AtelierSearchField(
                        value = consumptionSearch,
                        onValueChange = { consumptionSearch = it },
                        placeholder = "Buscar artículo o nota...",
                        testTag = "consumption_search_input",
                    )
                    AtelierFilterChipRow(
                        items = ConsumptionListFilter.entries,
                        selected = consumptionFilter,
                        label = { it.label },
                        onSelect = { consumptionFilter = it },
                    )
                    if (filteredConsumptions.isEmpty()) {
                        EmptyLedgerState("No hay consumos con ese filtro.")
                    } else {
                        Column {
                            filteredConsumptions.forEachIndexed { idx, item ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                val isCancelled = item.status == RecordStatus.ANULADA
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .alpha(if (isCancelled) 0.62f else 1f)
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(Formatters.formatShortDateTime(item.createdAtMillis), style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            StatusPill(
                                                text = if (item.reason == ConsumptionReason.MERMA) "Merma" else "Personal",
                                                tone = if (item.reason == ConsumptionReason.MERMA) BadgeTone.WARNING else BadgeTone.SECONDARY,
                                            )
                                        }
                                        Text(
                                            item.itemName,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        val noteStr = listOf(Formatters.formatQuantity(item.quantity, item.unit), item.notes).filter { it.isNotBlank() }.joinToString(" · ")
                                        Text(noteStr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            Formatters.formatCup(item.totalCost, dec),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                textDecoration = if (isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                                            ),
                                            color = if (isCancelled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                        )
                                        StatusPill(
                                            text = if (isCancelled) "Anulado" else "Activo",
                                            tone = if (isCancelled) BadgeTone.ERROR else BadgeTone.SUCCESS,
                                        )
                                        if (!isCancelled) {
                                            Text(
                                                "Anular",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { pendingCancel = item }
                                                    .padding(horizontal = 12.dp, vertical = 14.dp)
                                                    .testTag("cancel_consumption_${item.id}"),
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
                    historyCard(Modifier.weight(1.3f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    formCard(Modifier)
                    historyCard(Modifier)
                }
            }
        }
    }

    pendingCancel?.let { target ->
        var cancelReason by remember(target.id) { mutableStateOf("") }
        ImpactConfirmationDialog(
            kicker = "Trazabilidad",
            title = "Anular consumo",
            description = "El registro se conservará en el historial marcado como anulado y se revertirán sus efectos.",
            impactRows = listOf(
                ImpactRow("Artículo", target.itemName, BadgeTone.NEUTRAL),
                ImpactRow("Stock repuesto", "+${Formatters.formatQuantity(target.quantity, target.unit)}", BadgeTone.SUCCESS),
                ImpactRow("Gasto revertido", "-${Formatters.formatCup(target.totalCost, dec)}", BadgeTone.ERROR),
            ),
            confirmLabel = "Anular consumo",
            extraContent = {
                AtelierTextField(
                    label = "Motivo de anulación (opcional)",
                    value = cancelReason,
                    onValueChange = { cancelReason = it },
                    placeholder = "Ej.: registrado por error",
                )
            },
            onConfirm = {
                onCancelConsumption(target.id, cancelReason) {
                    pendingCancel = null
                }
            },
            onDismiss = { pendingCancel = null },
        )
    }
}
