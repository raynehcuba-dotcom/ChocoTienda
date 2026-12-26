package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Factory
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.RawMaterialEntity
import com.example.data.RecordStatus
import com.example.ui.components.AtelierCard
import com.example.ui.components.BadgeTone
import com.example.ui.components.EspressoHighlightCard
import com.example.ui.components.RatioProgressBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedTabBar
import com.example.ui.components.StatusPill
import com.example.ui.components.StockProgressBar
import com.example.ui.navigation.AppDestination
import com.example.ui.navigation.ChocoUiState
import com.example.ui.navigation.DashboardPeriod
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.chocoColors

@Composable
fun ResumenScreen(
    state: ChocoUiState,
    isWide: Boolean,
    onSelectPeriod: (DashboardPeriod) -> Unit,
    onNavigate: (AppDestination) -> Unit,
) {
    val dec = state.settings.decimals
    val periodStart = remember(state.period) {
        when (state.period) {
            DashboardPeriod.TODAY -> Formatters.startOfTodayMillis()
            DashboardPeriod.WEEK -> Formatters.daysAgoMillis(7, 0, 0)
            DashboardPeriod.MONTH -> Formatters.daysAgoMillis(30, 0, 0)
        }
    }

    val activeSales = remember(state.sales, periodStart) {
        state.sales.filter { it.status == RecordStatus.ACTIVA && it.createdAtMillis >= periodStart }
    }
    val salesTotal = activeSales.sumOf { it.total }
    val salesMargin = activeSales.sumOf { it.margin }
    val avgTicket = if (activeSales.isNotEmpty()) salesTotal / activeSales.size else 0.0
    val marginPct = if (salesTotal > 0) (salesMargin / salesTotal) * 100.0 else 0.0

    val activeBatches = remember(state.batches, periodStart) {
        state.batches.filter { it.status != RecordStatus.ANULADA && it.producedAtMillis >= periodStart }
    }
    val unitsProduced = activeBatches.sumOf { it.actualYield }

    val activeConsumptions = remember(state.consumptions, periodStart) {
        state.consumptions.filter { it.status == RecordStatus.ACTIVA && it.createdAtMillis >= periodStart }
    }
    val consumptionExpense = activeConsumptions.sumOf { it.totalCost }

    val materialsNeedingRestock = remember(state.materials) {
        state.materials.filter { it.stock <= it.minStock }.sortedBy { it.stock }
    }
    val displayMaterials = remember(state.materials, materialsNeedingRestock) {
        val restock = materialsNeedingRestock.take(4)
        if (restock.size >= 3) restock else (restock + state.materials.filter { it.stock > it.minStock }.take(3 - restock.size))
    }

    val materialsValue = remember(state.materials) { state.materials.sumOf { it.stock * it.avgCost } }
    val productsValue = remember(state.products) { state.products.sumOf { it.stock * it.avgCost } }
    val totalProductsUnits = remember(state.products) { state.products.sumOf { it.stock.toInt() } }

    val periodSuffix = when (state.period) {
        DashboardPeriod.TODAY -> "de hoy"
        DashboardPeriod.WEEK -> "7 días"
        DashboardPeriod.MONTH -> "del mes"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Period selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SegmentedTabBar(
                    tabs = DashboardPeriod.entries.map { it.label },
                    selectedIndex = DashboardPeriod.entries.indexOf(state.period),
                    onSelected = { onSelectPeriod(DashboardPeriod.entries[it]) },
                )
            }
        }

        // Dark Espresso Quick Actions Feature Panel
        item {
            EspressoHighlightCard(contentPadding = PaddingValues(20.dp)) {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "DE LA MATERIA PRIMA AL BOMBÓN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.chocoColors.accentBright,
                            )
                            Text(
                                text = "FLUJO DIARIO DEL OBRADOR",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Ejecuta el siguiente movimiento operativo sin salir del tablero principal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                        QuickActionGrid(
                            onNavigate = onNavigate,
                            isFourCols = true,
                            modifier = Modifier.weight(1.4f),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "DE LA MATERIA PRIMA AL BOMBÓN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.chocoColors.accentBright,
                            )
                            Text(
                                text = "FLUJO DIARIO DEL OBRADOR",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Ejecuta el siguiente movimiento operativo sin salir del tablero principal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                        QuickActionGrid(onNavigate = onNavigate, isFourCols = false)
                    }
                }
            }
        }

        // Architectural 3x2 Hairline KPI Grid
        item {
            val kpis = listOf(
                KpiData(
                    title = "VENTAS $periodSuffix".uppercase(),
                    value = Formatters.formatCup(salesTotal, dec),
                    subtitle = "${activeSales.size} operaciones · ticket ${Formatters.formatCup(avgTicket, 0)}",
                    icon = Icons.Rounded.PointOfSale,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    highlighted = true,
                ),
                KpiData(
                    title = "MARGEN ESTIMADO",
                    value = Formatters.formatCup(salesMargin, dec),
                    subtitle = "${Formatters.formatPercent(marginPct)} neto sobre ventas",
                    icon = Icons.Rounded.TrendingUp,
                    iconTint = MaterialTheme.chocoColors.success,
                ),
                KpiData(
                    title = "PRODUCCIÓN $periodSuffix".uppercase(),
                    value = "${activeBatches.size} LOTES",
                    subtitle = "$unitsProduced unidades elaboradas",
                    icon = Icons.Rounded.BakeryDining,
                    iconTint = MaterialTheme.colorScheme.secondary,
                ),
                KpiData(
                    title = "MATERIAS PRIMAS",
                    value = "${state.materials.size} INSUMOS",
                    subtitle = "${materialsNeedingRestock.size} requieren reposición",
                    icon = Icons.Rounded.Inventory2,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                KpiData(
                    title = "PRODUCTOS TERMINADOS",
                    value = "${state.products.size} REFERENCIAS",
                    subtitle = "$totalProductsUnits unidades en vitrina",
                    icon = Icons.Rounded.Inventory,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                KpiData(
                    title = "GASTOS POR CONSUMO",
                    value = Formatters.formatCup(consumptionExpense, dec),
                    subtitle = "${activeConsumptions.size} registros en obrador",
                    icon = Icons.Rounded.Receipt,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val cols = if (isWide) 3 else 2
                Column {
                    kpis.chunked(cols).forEachIndexed { rowIdx, rowItems ->
                        if (rowIdx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            rowItems.forEachIndexed { colIdx, kpi ->
                                KpiTile(
                                    data = kpi,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                                if (colIdx < rowItems.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .background(MaterialTheme.colorScheme.outlineVariant),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Lower Split: Restock Ledger + Inventory Value Ledger
        item {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    RestockLedgerCard(
                        materials = displayMaterials,
                        onOpenInventory = { onNavigate(AppDestination.MATERIAS_PRIMAS) },
                        modifier = Modifier.weight(1.7f),
                    )
                    InventoryCapitalCard(
                        materialsValue = materialsValue,
                        productsValue = productsValue,
                        consumptionExpense = consumptionExpense,
                        salesTotal = salesTotal,
                        decimals = dec,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    RestockLedgerCard(
                        materials = displayMaterials,
                        onOpenInventory = { onNavigate(AppDestination.MATERIAS_PRIMAS) },
                    )
                    InventoryCapitalCard(
                        materialsValue = materialsValue,
                        productsValue = productsValue,
                        consumptionExpense = consumptionExpense,
                        salesTotal = salesTotal,
                        decimals = dec,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionGrid(
    onNavigate: (AppDestination) -> Unit,
    isFourCols: Boolean,
    modifier: Modifier = Modifier,
) {
    val actions = listOf(
        Triple("Registrar compra", Icons.Rounded.LocalShipping, AppDestination.PROVEEDORES_COMPRAS to false),
        Triple("Crear lote", Icons.Rounded.Factory, AppDestination.PRODUCCION_LOTES to false),
        Triple("Registrar consumo", Icons.Rounded.Assignment, AppDestination.CONSUMOS_GASTOS to false),
        Triple("Registrar venta", Icons.Rounded.ReceiptLong, AppDestination.VENTAS_CAJA to true),
    )

    if (isFourCols) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            actions.forEach { (label, icon, target) ->
                QuickActionTile(
                    label = label,
                    icon = icon,
                    highlighted = target.second,
                    onClick = { onNavigate(target.first) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            actions.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { (label, icon, target) ->
                        QuickActionTile(
                            label = label,
                            icon = icon,
                            highlighted = target.second,
                            onClick = { onNavigate(target.first) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val choco = MaterialTheme.chocoColors
    Surface(
        color = if (highlighted) choco.accentBright else MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, if (highlighted) choco.accentBright else MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .heightIn(min = 84.dp)
            .clickable(onClick = onClick)
            .testTag("quick_${label.lowercase().replace(" ", "_")}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) choco.onAccentBright else choco.accentBright,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) choco.onAccentBright else MaterialTheme.colorScheme.onPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class KpiData(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: ImageVector,
    val iconTint: Color,
    val highlighted: Boolean = false,
)

@Composable
private fun KpiTile(
    data: KpiData,
    modifier: Modifier = Modifier,
) {
    val bg = if (data.highlighted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest
    val titleColor = if (data.highlighted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .background(bg)
            .heightIn(min = 112.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = data.title,
                style = MaterialTheme.typography.labelSmall,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = data.icon,
                contentDescription = null,
                tint = data.iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = data.value,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = data.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RestockLedgerCard(
    materials: List<RawMaterialEntity>,
    onOpenInventory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AtelierCard(modifier = modifier) {
        SectionHeader(
            kicker = "Almacén de insumos",
            title = "Materias primas por reponer",
            trailing = {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onOpenInventory)
                        .testTag("open_inventory_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Ver inventario",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Ver inventario",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.small),
        ) {
            materials.forEachIndexed { idx, mat ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val (label, tone) = when {
                    mat.stock <= 0.0 -> "Agotado" to BadgeTone.ERROR
                    mat.stock <= mat.minStock -> "Bajo mínimo" to BadgeTone.WARNING
                    else -> "Normal" to BadgeTone.SUCCESS
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = mat.code,
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = mat.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Stock: ${Formatters.formatQuantity(mat.stock, mat.unit)} · Mín: ${Formatters.formatQuantity(mat.minStock, mat.unit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StockProgressBar(
                            current = mat.stock,
                            minOrTarget = mat.minStock,
                            modifier = Modifier.padding(top = 4.dp, end = 12.dp),
                        )
                    }
                    StatusPill(text = label, tone = tone)
                }
            }
        }
    }
}

@Composable
private fun InventoryCapitalCard(
    materialsValue: Double,
    productsValue: Double,
    consumptionExpense: Double,
    salesTotal: Double,
    decimals: Int,
    modifier: Modifier = Modifier,
) {
    val total = materialsValue + productsValue
    val shrinkRatio = if (salesTotal > 0.0) (consumptionExpense / salesTotal).toFloat() else 0f
    AtelierCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "VALOR DE INVENTARIO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = "CAPITAL EN EXISTENCIAS",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Insumos", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Formatters.formatCup(materialsValue, decimals), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Terminados", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Formatters.formatCup(productsValue, decimals), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Total", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    Formatters.formatCup(total, decimals),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (salesTotal > 0.0) {
            RatioProgressBar(
                label = "Mermas / consumos vs. ventas",
                valueLabel = Formatters.formatPercent(shrinkRatio * 100.0),
                ratio = shrinkRatio,
                tone = if (shrinkRatio > 0.1f) BadgeTone.ERROR else if (shrinkRatio > 0.05f) BadgeTone.WARNING else BadgeTone.SUCCESS,
            )
        }
        Text(
            text = "Valor estimado con el costo promedio registrado en cada compra y lote.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
