package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FinishedProductEntity
import com.example.data.Formatters
import com.example.ui.components.AtelierCard
import com.example.ui.components.AtelierFilterChipRow
import com.example.ui.components.AtelierSearchField
import com.example.ui.components.AtelierSecondaryButton
import com.example.ui.components.AtelierTextField
import com.example.ui.components.BadgeTone
import com.example.ui.components.CaramelPrimaryButton
import com.example.ui.components.CountBadge
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.EspressoHighlightCard
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StockProgressBar
import com.example.ui.navigation.ChocoUiState
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.chocoColors

private enum class ProductStatusFilter(val label: String) {
    ALL("Todos"),
    ACTIVE("Activos"),
    OUT_OF_STOCK("Sin stock"),
    INACTIVE("Inactivos"),
}

@Composable
fun ProductosTerminadosScreen(
    state: ChocoUiState,
    isWide: Boolean,
    onUpdateProduct: (id: Long, name: String, code: String, salePrice: Double, active: Boolean, onSuccess: () -> Unit) -> Unit,
    onSaveProductPhoto: (productId: Long, uri: Uri, onSuccess: (String) -> Unit) -> Unit,
    onClearProductPhoto: (productId: Long, onSuccess: () -> Unit) -> Unit,
) {
    val dec = state.settings.decimals
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ProductStatusFilter.ALL) }
    var editing by remember { mutableStateOf<FinishedProductEntity?>(null) }

    val activeProducts = remember(state.products) { state.products.filter { it.active } }
    val totalUnits = remember(state.products) { state.products.sumOf { it.stock.toInt() } }
    val totalValue = remember(state.products) { state.products.sumOf { it.stock * it.avgCost } }
    val avgMarginPct = remember(activeProducts) {
        val margins = activeProducts.filter { it.salePrice > 0 }.map { ((it.salePrice - it.avgCost) / it.salePrice) * 100.0 }
        if (margins.isNotEmpty()) margins.average() else 0.0
    }

    val filtered = remember(state.products, search, filter) {
        val q = search.trim().lowercase()
        state.products.filter { p ->
            val matchQ = q.isEmpty() || p.name.lowercase().contains(q) || p.code.lowercase().contains(q)
            val matchS = when (filter) {
                ProductStatusFilter.ALL -> true
                ProductStatusFilter.ACTIVE -> p.active
                ProductStatusFilter.OUT_OF_STOCK -> p.stock <= 0.0
                ProductStatusFilter.INACTIVE -> !p.active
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
                text = "Existencias valorizadas al costo promedio de producción, fotografías opcionales y control de márgenes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // KPI Strip
        item {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AtelierCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
                        Text("UNIDADES EN STOCK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$totalUnits", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                        Text("Distribuidas en ${activeProducts.size} productos activos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    EspressoHighlightCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
                        Text("VALOR EN INVENTARIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                        Text(Formatters.formatCup(totalValue, dec), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Al costo promedio de obrador", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                    AtelierCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
                        Text("MARGEN PROMEDIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatPercent(avgMarginPct), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.secondary)
                        Text("Sobre precio de venta vigente", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EspressoHighlightCard(contentPadding = PaddingValues(16.dp)) {
                        Text("VALOR EN INVENTARIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                        Text(Formatters.formatCup(totalValue, dec), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Al costo promedio de obrador", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AtelierCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
                            Text("UNIDADES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$totalUnits", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                            Text("${activeProducts.size} activos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AtelierCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
                            Text("MARGEN PROM.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatPercent(avgMarginPct), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.secondary)
                            Text("Sobre venta", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Products Catalog Card
        item {
            AtelierCard {
                SectionHeader(
                    kicker = "Productos",
                    title = "Bombones y dulces disponibles",
                    trailing = { CountBadge(filtered.size) },
                )
                AtelierSearchField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Buscar producto por nombre o código...",
                    testTag = "product_search_input",
                )
                AtelierFilterChipRow(
                    items = ProductStatusFilter.entries,
                    selected = filter,
                    label = { it.label },
                    onSelect = { filter = it },
                    countFor = { f ->
                        when (f) {
                            ProductStatusFilter.ALL -> state.products.size
                            ProductStatusFilter.ACTIVE -> state.products.count { it.active }
                            ProductStatusFilter.OUT_OF_STOCK -> state.products.count { it.stock <= 0.0 }
                            ProductStatusFilter.INACTIVE -> state.products.count { !it.active }
                        }
                    },
                )

                if (filtered.isEmpty()) {
                    EmptyLedgerState("No se encontraron productos terminados.")
                } else {
                    Column {
                        filtered.forEachIndexed { idx, prod ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val marginAmt = prod.salePrice - prod.avgCost
                            val marginPct = if (prod.salePrice > 0) (marginAmt / prod.salePrice) * 100.0 else 0.0
                            val stockValue = prod.stock * prod.avgCost

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editing = prod }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProductThumbnail(
                                    photoPath = prod.photoPath,
                                    productName = prod.name,
                                    size = 48.dp,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(prod.code, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        StatusPill(
                                            text = if (prod.active) "Activo" else "Inactivo",
                                            tone = if (prod.active) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
                                        )
                                    }
                                    Text(
                                        text = prod.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (prod.active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${prod.stock.toInt()} u · Costo ${Formatters.formatCup(prod.avgCost, dec)} · Venta ${Formatters.formatCup(prod.salePrice, dec)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    StockProgressBar(
                                        current = prod.stock,
                                        minOrTarget = 12.0,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = Formatters.formatCup(stockValue, dec),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "+${Formatters.formatPercent(marginPct)}",
                                        style = MonoTextStyle,
                                        color = if (prod.active) MaterialTheme.chocoColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Editar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .heightIn(min = 24.dp)
                                            .padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { prod ->
        var editName by remember(prod.id) { mutableStateOf(prod.name) }
        var editCode by remember(prod.id) { mutableStateOf(prod.code) }
        var editPrice by remember(prod.id) { mutableStateOf(prod.salePrice.toString()) }
        var editActive by remember(prod.id) { mutableStateOf(prod.active) }
        var currentPhotoPath by remember(prod.id) { mutableStateOf(prod.photoPath) }

        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                onSaveProductPhoto(prod.id, uri) { newPath ->
                    currentPhotoPath = newPath
                }
            }
        }

        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.large,
            title = {
                Column {
                    Text("PRODUCTOS TERMINADOS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text("EDITAR PRODUCTO", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Photo Picker Row (Zero-permission Android Photo Picker)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProductThumbnail(
                            photoPath = currentPhotoPath,
                            productName = editName.ifBlank { prod.name },
                            size = 64.dp,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AtelierSecondaryButton(
                                text = if (currentPhotoPath.isBlank()) "Elegir foto" else "Cambiar foto",
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "pick_product_photo_button",
                            )
                            if (currentPhotoPath.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            onClearProductPhoto(prod.id) { currentPhotoPath = "" }
                                        }
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Quitar foto",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        "Quitar foto",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.AddAPhoto,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        "Se guarda en el equipo",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    AtelierTextField("Nombre", editName, { editName = it })
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierTextField("Código", editCode, { editCode = it }, isMono = true, modifier = Modifier.weight(1f))
                        AtelierTextField("Precio (CUP)", editPrice, { editPrice = it }, isNumeric = true, modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Disponible para venta", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = editActive,
                            onCheckedChange = { editActive = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary),
                        )
                    }
                    Text(
                        "Cambiar el código no afectará a las ventas ni lotes históricos asociados.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                CaramelPrimaryButton(
                    text = "Guardar cambios",
                    onClick = {
                        onUpdateProduct(prod.id, editName, editCode, editPrice.toDoubleOrNull() ?: prod.salePrice, editActive) {
                            editing = null
                        }
                    },
                )
            },
            dismissButton = {
                AtelierSecondaryButton(text = "Cancelar", onClick = { editing = null })
            },
        )
    }
}
