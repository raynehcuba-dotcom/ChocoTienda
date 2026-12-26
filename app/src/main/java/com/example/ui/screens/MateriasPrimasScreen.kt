package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.RawMaterialEntity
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
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StockProgressBar
import com.example.ui.navigation.ChocoUiState
import com.example.ui.theme.MonoTextStyle

private enum class StockFilter(val label: String) {
    ALL("Todos"),
    LOW("Bajo mínimo"),
    EMPTY("Agotado"),
    NORMAL("Normal"),
}

@Composable
fun MateriasPrimasScreen(
    state: ChocoUiState,
    isWide: Boolean,
    onAddMaterial: (name: String, code: String, unit: String, minStock: Double, onSuccess: () -> Unit) -> Unit,
    onUpdateMaterial: (RawMaterialEntity, onSuccess: () -> Unit) -> Unit,
) {
    val dec = state.settings.decimals
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("g") }
    var minStockText by remember { mutableStateOf("500") }

    var searchQuery by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf(StockFilter.ALL) }
    var editingMaterial by remember { mutableStateOf<RawMaterialEntity?>(null) }

    val units = remember { listOf("g", "kg", "ml", "l", "unidad") }

    val outOfStockCount = remember(state.materials) { state.materials.count { it.stock <= 0.0 } }
    val lowStockCount = remember(state.materials) { state.materials.count { it.stock > 0.0 && it.stock <= it.minStock } }

    val filtered = remember(state.materials, searchQuery, stockFilter) {
        val q = searchQuery.trim().lowercase()
        state.materials.filter { m ->
            val matchQ = q.isEmpty() || m.name.lowercase().contains(q) || m.code.lowercase().contains(q)
            val matchS = when (stockFilter) {
                StockFilter.ALL -> true
                StockFilter.NORMAL -> m.stock > m.minStock
                StockFilter.LOW -> m.stock > 0.0 && m.stock <= m.minStock
                StockFilter.EMPTY -> m.stock <= 0.0
            }
            matchQ && matchS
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
                text = "Registra ingredientes y controla su existencia, stock mínimo y costo promedio ponderado.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            val formCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Alta rápida",
                        title = "Agregar materia prima",
                        trailing = {
                            Text("NUEVO", style = MonoTextStyle, color = MaterialTheme.colorScheme.secondary)
                        },
                    )
                    AtelierTextField(
                        label = "Nombre",
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "Chocolate oscuro 70%",
                        testTag = "material_name_input",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierTextField(
                            label = "Código",
                            value = code,
                            onValueChange = { code = it },
                            placeholder = "MP-015",
                            isMono = true,
                            modifier = Modifier.weight(1f),
                            testTag = "material_code_input",
                        )
                        AtelierDropdown(
                            label = "Unidad",
                            selectedText = unit,
                            options = units,
                            optionLabel = { it },
                            onOptionSelected = { unit = it },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AtelierTextField(
                        label = "Stock mínimo",
                        value = minStockText,
                        onValueChange = { minStockText = it },
                        isNumeric = true,
                        testTag = "material_min_input",
                    )
                    Text(
                        text = "Usa la misma unidad al registrar compras y al definir las recetas del obrador.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CaramelPrimaryButton(
                        text = "Guardar materia prima",
                        onClick = {
                            val minVal = minStockText.toDoubleOrNull() ?: 0.0
                            onAddMaterial(name, code, unit, minVal) {
                                name = ""
                                code = ""
                                minStockText = "500"
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "save_material_button",
                    )
                }
            }

            val listCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Existencias",
                        title = "Inventario de insumos",
                        trailing = { CountBadge(filtered.size) },
                    )
                    AtelierSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Buscar insumo por nombre o código...",
                        testTag = "material_search_input",
                    )
                    AtelierFilterChipRow(
                        items = StockFilter.entries,
                        selected = stockFilter,
                        label = { it.label },
                        onSelect = { stockFilter = it },
                        countFor = { f ->
                            when (f) {
                                StockFilter.ALL -> state.materials.size
                                StockFilter.NORMAL -> state.materials.count { it.stock > it.minStock }
                                StockFilter.LOW -> lowStockCount
                                StockFilter.EMPTY -> outOfStockCount
                            }
                        },
                    )
                    AnimatedVisibility(visible = outOfStockCount > 0 || lowStockCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = "Alerta de stock",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Atención: $outOfStockCount insumo(s) agotado(s) y $lowStockCount bajo stock mínimo.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyLedgerState("No se encontraron materias primas con ese filtro.")
                    } else {
                        Column {
                            filtered.forEachIndexed { idx, mat ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                val (statusText, tone) = when {
                                    mat.stock <= 0.0 -> "Agotado" to BadgeTone.ERROR
                                    mat.stock <= mat.minStock -> "Bajo mínimo" to BadgeTone.WARNING
                                    else -> "Normal" to BadgeTone.SUCCESS
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingMaterial = mat }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(mat.code, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            StatusPill(statusText, tone)
                                        }
                                        Text(
                                            text = mat.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${Formatters.formatQuantity(mat.stock, mat.unit)} / mín. ${Formatters.formatQuantity(mat.minStock, mat.unit)} · Prom. ${Formatters.formatCup(mat.avgCost, dec)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        StockProgressBar(
                                            current = mat.stock,
                                            minOrTarget = mat.minStock,
                                            modifier = Modifier.padding(top = 4.dp),
                                        )
                                    }
                                    IconButton(onClick = { editingMaterial = mat }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Editar ${mat.name}",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp),
                                        )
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
                    listCard(Modifier.weight(1.7f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    formCard(Modifier)
                    listCard(Modifier)
                }
            }
        }
    }

    editingMaterial?.let { current ->
        var editName by remember(current.id) { mutableStateOf(current.name) }
        var editMin by remember(current.id) { mutableStateOf(current.minStock.toString()) }
        AlertDialog(
            onDismissRequest = { editingMaterial = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.large,
            title = {
                Text("EDITAR INSUMO (${current.code})", style = MaterialTheme.typography.headlineMedium)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AtelierTextField(label = "Nombre", value = editName, onValueChange = { editName = it })
                    AtelierTextField(label = "Stock mínimo (${current.unit})", value = editMin, onValueChange = { editMin = it }, isNumeric = true)
                }
            },
            confirmButton = {
                CaramelPrimaryButton(
                    text = "Guardar",
                    onClick = {
                        onUpdateMaterial(current.copy(name = editName, minStock = editMin.toDoubleOrNull() ?: current.minStock)) {
                            editingMaterial = null
                        }
                    },
                )
            },
            dismissButton = {
                AtelierSecondaryButton(text = "Cancelar", onClick = { editingMaterial = null })
            },
        )
    }
}
