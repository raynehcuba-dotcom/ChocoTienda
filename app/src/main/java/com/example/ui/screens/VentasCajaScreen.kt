package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.DraftSaleLine
import com.example.data.Formatters
import com.example.data.PaymentChannel
import com.example.data.RecordStatus
import com.example.data.SaleEntity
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
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedTabBar
import com.example.ui.components.StatusPill
import com.example.ui.navigation.ChocoUiState
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.chocoColors
import kotlin.math.abs

private enum class SaleListFilter(val label: String) {
    ALL("Todas"),
    CASH("Efectivo"),
    TRANSFER("Transferencia"),
    CANCELLED("Anuladas"),
}

private enum class CashClosePeriod(val label: String) {
    TODAY("Hoy"),
    YESTERDAY("Ayer"),
    WEEK("7 días"),
}

@Composable
fun VentasCajaScreen(
    state: ChocoUiState,
    isWide: Boolean,
    onRegisterSale: (lines: List<DraftSaleLine>, tip: Double, paymentChannel: String, onSuccess: () -> Unit) -> Unit,
    onCancelSale: (Long) -> Unit,
    onShareCashClose: (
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
    ) -> Unit,
) {
    val dec = state.settings.decimals
    var activeTab by remember { mutableIntStateOf(0) }

    // POS State
    val sellableProducts = remember(state.products) { state.products.filter { it.active } }
    var selectedProductId by remember { mutableStateOf<Long?>(null) }
    var qtyText by remember { mutableStateOf("2") }
    var priceText by remember { mutableStateOf("95.00") }
    var discountText by remember { mutableStateOf("0") }
    var tipText by remember { mutableStateOf("0") }
    var paymentChannel by remember { mutableStateOf(PaymentChannel.EFECTIVO) }
    val ticketLines = remember { mutableStateListOf<DraftSaleLine>() }

    // Recent Sales Search/Filter & Void Confirmation
    var saleSearch by remember { mutableStateOf("") }
    var saleFilter by remember { mutableStateOf(SaleListFilter.ALL) }
    var pendingCancelSale by remember { mutableStateOf<SaleEntity?>(null) }
    val productsById = remember(state.products) { state.products.associateBy { it.id } }
    val saleLinesBySaleId = remember(state.saleLines) { state.saleLines.groupBy { it.saleId } }

    // Cash Close State
    var closePeriod by remember { mutableStateOf(CashClosePeriod.TODAY) }
    var openingFloatText by remember { mutableStateOf("0") }
    var countedCashText by remember { mutableStateOf("") }

    LaunchedEffect(sellableProducts) {
        if (selectedProductId == null && sellableProducts.isNotEmpty()) {
            val first = sellableProducts.first()
            selectedProductId = first.id
            priceText = first.salePrice.toString()
        }
    }

    val selectedProduct = sellableProducts.firstOrNull { it.id == selectedProductId }
    val nextTicketNum = (state.sales.maxOfOrNull { it.ticketNumber } ?: 0) + 1

    val subtotal = ticketLines.sumOf { it.lineTotal }
    val tipVal = tipText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalToCharge = subtotal + tipVal
    val estMargin = ticketLines.sumOf { it.lineTotal - it.lineCost }

    val filteredSales = remember(state.sales, saleSearch, saleFilter) {
        val q = saleSearch.trim().lowercase()
        state.sales.filter { s ->
            val matchQ = q.isEmpty() ||
                s.primaryProductName.lowercase().contains(q) ||
                s.ticketNumber.toString().contains(q)
            val matchF = when (saleFilter) {
                SaleListFilter.ALL -> true
                SaleListFilter.CASH -> s.status == RecordStatus.ACTIVA && s.paymentChannel == PaymentChannel.EFECTIVO
                SaleListFilter.TRANSFER -> s.status == RecordStatus.ACTIVA && s.paymentChannel == PaymentChannel.TRANSFERENCIA
                SaleListFilter.CANCELLED -> s.status == RecordStatus.ANULADA
            }
            matchQ && matchF
        }
    }

    // Period Range for Daily Cash Close
    val startOfToday = remember { Formatters.startOfTodayMillis() }
    val (rangeStart, rangeEnd) = remember(closePeriod, startOfToday) {
        when (closePeriod) {
            CashClosePeriod.TODAY -> startOfToday to Long.MAX_VALUE
            CashClosePeriod.YESTERDAY -> (startOfToday - 86_400_000L) to startOfToday
            CashClosePeriod.WEEK -> Formatters.daysAgoMillis(7, 0, 0) to Long.MAX_VALUE
        }
    }

    val periodSalesAll = remember(state.sales, rangeStart, rangeEnd) {
        state.sales.filter { it.createdAtMillis in rangeStart until rangeEnd }
    }
    val periodActiveSales = periodSalesAll.filter { it.status == RecordStatus.ACTIVA }
    val periodCancelledCount = periodSalesAll.count { it.status == RecordStatus.ANULADA }

    val periodCashPurchases = remember(state.purchases, rangeStart, rangeEnd) {
        state.purchases.filter { it.paymentChannel == PaymentChannel.EFECTIVO && it.dateMillis in rangeStart until rangeEnd }
            .sumOf { it.totalAmount }
    }
    val periodConsumptions = remember(state.consumptions, rangeStart, rangeEnd) {
        state.consumptions.filter { it.status == RecordStatus.ACTIVA && it.createdAtMillis in rangeStart until rangeEnd }
            .sumOf { it.totalCost }
    }

    val cashSales = periodActiveSales.filter { it.paymentChannel == PaymentChannel.EFECTIVO }
    val transferSales = periodActiveSales.filter { it.paymentChannel == PaymentChannel.TRANSFERENCIA }

    val cashSubtotal = cashSales.sumOf { it.subtotal }
    val cashTips = cashSales.sumOf { it.tip }
    val transferSubtotal = transferSales.sumOf { it.subtotal }
    val transferTips = transferSales.sumOf { it.tip }
    val transferMargin = transferSales.sumOf { it.margin }
    val discountsTotal = periodActiveSales.sumOf { it.discountTotal }
    val totalConsolidated = (cashSubtotal + cashTips - periodCashPurchases) + (transferSubtotal + transferTips)
    val grossMargin = periodActiveSales.sumOf { it.margin }
    val netProfit = grossMargin - periodConsumptions

    val openingFloat = openingFloatText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val expectedDrawer = openingFloat + cashSubtotal + cashTips - periodCashPurchases
    val countedCash = countedCashText.toDoubleOrNull()?.takeIf { countedCashText.isNotBlank() }
    val drawerDiff = countedCash?.let { it - expectedDrawer }

    val todayQuickTotal = remember(state.sales, state.purchases, startOfToday) {
        val activeToday = state.sales.filter { it.status == RecordStatus.ACTIVA && it.createdAtMillis >= startOfToday }
        val cashPurchToday = state.purchases.filter { it.paymentChannel == PaymentChannel.EFECTIVO && it.dateMillis >= startOfToday }.sumOf { it.totalAmount }
        activeToday.sumOf { it.subtotal + it.tip } - cashPurchToday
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
                SegmentedTabBar(
                    tabs = listOf("Punto de venta", "Cierre de caja"),
                    selectedIndex = activeTab,
                    onSelected = { activeTab = it },
                )
            }
        }

        item {
            Text(
                text = "CAJA HOY: ${Formatters.formatCup(todayQuickTotal, dec)}",
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        if (activeTab == 0) {
            item {
                val posForm: @Composable (Modifier) -> Unit = { mod ->
                    AtelierCard(modifier = mod) {
                        SectionHeader(
                            kicker = "Punto de venta",
                            title = "Nueva venta",
                            trailing = { Text("TICKET #$nextTicketNum", style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            selectedProduct?.let { prod ->
                                ProductThumbnail(
                                    photoPath = prod.photoPath,
                                    productName = prod.name,
                                    size = 48.dp,
                                )
                            }
                            AtelierDropdown(
                                label = "Producto",
                                selectedText = selectedProduct?.let { "${it.name} (${it.stock.toInt()} u · ${Formatters.formatCup(it.salePrice, dec)})" }.orEmpty(),
                                options = sellableProducts,
                                optionLabel = { "${it.name} (${it.stock.toInt()} u · ${Formatters.formatCup(it.salePrice, dec)})" },
                                onOptionSelected = {
                                    selectedProductId = it.id
                                    priceText = it.salePrice.toString()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AtelierTextField("Cantidad", qtyText, { qtyText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                            AtelierTextField("Precio", priceText, { priceText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                            if (state.settings.allowDiscounts) {
                                AtelierTextField("Descuento", discountText, { discountText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                            }
                        }
                        AtelierSecondaryButton(
                            text = "Agregar línea al ticket",
                            onClick = {
                                val prod = selectedProduct ?: return@AtelierSecondaryButton
                                val qty = (qtyText.toIntOrNull() ?: 0).coerceAtLeast(1)
                                val price = priceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: prod.salePrice
                                val disc = if (state.settings.allowDiscounts) discountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0 else 0.0
                                ticketLines.add(
                                    DraftSaleLine(
                                        productId = prod.id,
                                        productCode = prod.code,
                                        productName = prod.name,
                                        quantity = qty,
                                        unitPrice = price,
                                        unitCost = prod.avgCost,
                                        discount = disc,
                                    ),
                                )
                                qtyText = "1"
                                discountText = "0"
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "add_sale_line_button",
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "LÍNEAS EN TICKET (${ticketLines.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (ticketLines.isEmpty()) {
                                    Text(
                                        "Agrega productos para calcular el cobro.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    ticketLines.forEachIndexed { idx, line ->
                                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            ProductThumbnail(
                                                photoPath = productsById[line.productId]?.photoPath.orEmpty(),
                                                productName = line.productName,
                                                size = 36.dp,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${line.quantity} × ${line.productName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                                Text(
                                                    "${Formatters.formatCup(line.unitPrice, dec)} c/u" + if (line.discount > 0) " · Desc. ${Formatters.formatCup(line.discount, dec)}" else "",
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Text(Formatters.formatCup(line.lineTotal, dec), style = MaterialTheme.typography.labelMedium)
                                            IconButton(onClick = { ticketLines.removeAt(idx) }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Quitar línea", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AtelierTextField("Propina (CUP)", tipText, { tipText = it }, isNumeric = true, modifier = Modifier.weight(1f))
                            AtelierDropdown(
                                label = "Forma de pago",
                                selectedText = if (paymentChannel == PaymentChannel.EFECTIVO) "Efectivo" else "Transferencia",
                                options = listOf(PaymentChannel.EFECTIVO, PaymentChannel.TRANSFERENCIA),
                                optionLabel = { if (it == PaymentChannel.EFECTIVO) "Efectivo" else "Transferencia" },
                                onOptionSelected = { paymentChannel = it },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        EspressoHighlightCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Subtotal de productos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.surfaceVariant)
                                Text(Formatters.formatCup(subtotal, dec), style = MonoTextStyle, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Propina", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.surfaceVariant)
                                Text(Formatters.formatCup(tipVal, dec), style = MonoTextStyle, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("TOTAL A COBRAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                                    Text("Margen est.: ${Formatters.formatCup(estMargin, dec)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Text(
                                    Formatters.formatCup(totalToCharge, dec),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.chocoColors.accentBright,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AtelierSecondaryButton(
                                text = "Limpiar",
                                onClick = {
                                    ticketLines.clear()
                                    tipText = "0"
                                },
                                modifier = Modifier.weight(1f),
                            )
                            CaramelPrimaryButton(
                                text = "Registrar venta",
                                onClick = {
                                    onRegisterSale(ticketLines.toList(), tipVal, paymentChannel) {
                                        ticketLines.clear()
                                        tipText = "0"
                                    }
                                },
                                modifier = Modifier.weight(1.3f),
                                testTag = "register_sale_button",
                            )
                        }
                    }
                }

                val recentSalesCard: @Composable (Modifier) -> Unit = { mod ->
                    AtelierCard(modifier = mod) {
                        SectionHeader(
                            kicker = "Movimientos",
                            title = "Ventas recientes",
                            trailing = { CountBadge(filteredSales.size) },
                        )
                        AtelierSearchField(
                            value = saleSearch,
                            onValueChange = { saleSearch = it },
                            placeholder = "Buscar ticket o producto...",
                            testTag = "sale_search_input",
                        )
                        AtelierFilterChipRow(
                            items = SaleListFilter.entries,
                            selected = saleFilter,
                            label = { it.label },
                            onSelect = { saleFilter = it },
                        )
                        if (filteredSales.isEmpty()) {
                            EmptyLedgerState("No hay ventas con ese filtro.")
                        } else {
                            Column {
                                filteredSales.forEachIndexed { idx, sale ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    val isCancelled = sale.status == RecordStatus.ANULADA
                                    val firstLineProductId = saleLinesBySaleId[sale.id]?.firstOrNull()?.productId
                                    val thumbPath = firstLineProductId?.let { productsById[it]?.photoPath }.orEmpty()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(if (isCancelled) 0.62f else 1f)
                                            .padding(vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ProductThumbnail(
                                            photoPath = thumbPath,
                                            productName = sale.primaryProductName,
                                            size = 40.dp,
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "${Formatters.formatShortDateTime(sale.createdAtMillis)} · #${sale.ticketNumber} · ${if (sale.paymentChannel == PaymentChannel.EFECTIVO) "Efectivo" else "Transf."}",
                                                style = MonoTextStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                sale.primaryProductName,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    textDecoration = if (isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                                                ),
                                                color = if (isCancelled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                            )
                                            val meta = buildString {
                                                append("${sale.totalUnits} u")
                                                if (sale.tip > 0) append(" · Propina ${Formatters.formatCup(sale.tip, dec)}")
                                                if (sale.discountTotal > 0) append(" · Desc. ${Formatters.formatCup(sale.discountTotal, dec)}")
                                            }
                                            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                Formatters.formatCup(sale.total, dec),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    textDecoration = if (isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                                                ),
                                                color = if (isCancelled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                            )
                                            if (!isCancelled) {
                                                Text("+${Formatters.formatCup(sale.margin, dec)}", style = MonoTextStyle, color = MaterialTheme.chocoColors.success)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                StatusPill(
                                                    text = if (isCancelled) "Anulada" else "Activa",
                                                    tone = if (isCancelled) BadgeTone.ERROR else BadgeTone.SUCCESS,
                                                )
                                                if (!isCancelled) {
                                                    Text(
                                                        "Anular",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clickable { pendingCancelSale = sale }
                                                            .padding(horizontal = 12.dp, vertical = 14.dp)
                                                            .testTag("cancel_sale_${sale.id}"),
                                                    )
                                                }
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
                        posForm(Modifier.weight(1f))
                        recentSalesCard(Modifier.weight(1.25f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        posForm(Modifier)
                        recentSalesCard(Modifier)
                    }
                }
            }
        } else {
            // TAB 2: CIERRE DE CAJA DIARIO
            item {
                AtelierFilterChipRow(
                    items = CashClosePeriod.entries,
                    selected = closePeriod,
                    label = { it.label },
                    onSelect = { closePeriod = it },
                )
            }

            item {
                val cashCard: @Composable (Modifier) -> Unit = { mod ->
                    AtelierCard(modifier = mod) {
                        SectionHeader("Canal físico", "Efectivo en caja", trailing = { Text("${cashSales.size} OPS", style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) })
                        CashRow("Fondo inicial", Formatters.formatCup(openingFloat, dec), MaterialTheme.colorScheme.onSurface)
                        CashRow("Ventas efectivo", Formatters.formatCup(cashSubtotal, dec), MaterialTheme.colorScheme.primary)
                        CashRow("Propinas efectivo", Formatters.formatCup(cashTips, dec), MaterialTheme.colorScheme.primary)
                        CashRow("Compras en efectivo", Formatters.formatCup(-periodCashPurchases, dec), MaterialTheme.colorScheme.error)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        CashRow("Esperado en gaveta", Formatters.formatCup(expectedDrawer, dec), MaterialTheme.colorScheme.secondary)
                    }
                }
                val transferCard: @Composable (Modifier) -> Unit = { mod ->
                    AtelierCard(modifier = mod) {
                        SectionHeader("Canal digital", "Transferencia", trailing = { Text("${transferSales.size} OPS", style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) })
                        CashRow("Ventas transferencia", Formatters.formatCup(transferSubtotal, dec), MaterialTheme.colorScheme.primary)
                        CashRow("Propinas", Formatters.formatCup(transferTips, dec), MaterialTheme.colorScheme.primary)
                        CashRow("Margen del canal", "+${Formatters.formatCup(transferMargin, dec)}", MaterialTheme.chocoColors.success)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        CashRow("Consumos y mermas", Formatters.formatCup(-periodConsumptions, dec), MaterialTheme.colorScheme.error)
                    }
                }
                val totalCard: @Composable (Modifier) -> Unit = { mod ->
                    EspressoHighlightCard(modifier = mod, contentPadding = PaddingValues(20.dp)) {
                        Text("CIERRE CONSOLIDADO (${closePeriod.label.uppercase()})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                        Text(Formatters.formatCup(totalConsolidated, dec), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("${periodActiveSales.size} ventas activas · $periodCancelledCount anulada(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.surfaceVariant)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Margen bruto", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.surfaceVariant)
                            Text(Formatters.formatCup(grossMargin, dec), style = MonoTextStyle, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ganancia neta est.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.chocoColors.accentBright)
                            Text(Formatters.formatCup(netProfit, dec), style = MonoTextStyle, color = MaterialTheme.chocoColors.accentBright)
                        }
                    }
                }

                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        cashCard(Modifier.weight(1f))
                        transferCard(Modifier.weight(1f))
                        totalCard(Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        totalCard(Modifier)
                        cashCard(Modifier)
                        transferCard(Modifier)
                    }
                }
            }

            item {
                AtelierCard {
                    SectionHeader(
                        kicker = "Arqueo y comprobante",
                        title = "Cuadre de caja diario",
                        trailing = {
                            if (drawerDiff != null) {
                                val (lbl, tone) = when {
                                    abs(drawerDiff) < 0.01 -> "Cuadre exacto" to BadgeTone.SUCCESS
                                    drawerDiff > 0 -> "Sobrante" to BadgeTone.WARNING
                                    else -> "Faltante" to BadgeTone.ERROR
                                }
                                StatusPill(lbl, tone)
                            }
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierTextField(
                            label = "Fondo inicial (CUP)",
                            value = openingFloatText,
                            onValueChange = { openingFloatText = it },
                            isNumeric = true,
                            modifier = Modifier.weight(1f),
                            testTag = "cash_float_input",
                        )
                        AtelierTextField(
                            label = "Efectivo contado (CUP)",
                            value = countedCashText,
                            onValueChange = { countedCashText = it },
                            placeholder = Formatters.formatCup(expectedDrawer, dec, ""),
                            isNumeric = true,
                            modifier = Modifier.weight(1f),
                            testTag = "cash_counted_input",
                        )
                    }
                    AnimatedVisibility(visible = drawerDiff != null) {
                        val diff = drawerDiff ?: 0.0
                        val diffLabel = when {
                            abs(diff) < 0.01 -> "El efectivo físico coincide exactamente con lo esperado en caja."
                            diff > 0 -> "Sobrante en gaveta: +${Formatters.formatCup(diff, dec)}"
                            else -> "Faltante en gaveta: ${Formatters.formatCup(diff, dec)}"
                        }
                        Surface(
                            color = when {
                                abs(diff) < 0.01 -> MaterialTheme.chocoColors.successContainer
                                diff > 0 -> MaterialTheme.chocoColors.warningContainer
                                else -> MaterialTheme.colorScheme.errorContainer
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = diffLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    abs(diff) < 0.01 -> MaterialTheme.chocoColors.onSuccessContainer
                                    diff > 0 -> MaterialTheme.chocoColors.onWarningContainer
                                    else -> MaterialTheme.colorScheme.onErrorContainer
                                },
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    CaramelPrimaryButton(
                        text = "Compartir y registrar cierre",
                        onClick = {
                            onShareCashClose(
                                closePeriod.label,
                                periodActiveSales.size,
                                periodCancelledCount,
                                cashSubtotal,
                                cashTips,
                                periodCashPurchases,
                                transferSubtotal,
                                transferTips,
                                discountsTotal,
                                periodConsumptions,
                                grossMargin,
                                openingFloat,
                                countedCash,
                                dec,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "share_cash_close_button",
                    )
                    Text(
                        text = "Al compartir, el cierre queda guardado automáticamente en el registro de auditoría.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    pendingCancelSale?.let { sale ->
        ImpactConfirmationDialog(
            kicker = "Ventas y caja · Ticket #${sale.ticketNumber}",
            title = "Anular venta",
            description = "El ticket permanecerá en el historial como anulado y se devolverán las unidades vendidas al inventario.",
            impactRows = listOf(
                ImpactRow("Producto", sale.primaryProductName, BadgeTone.NEUTRAL),
                ImpactRow("Stock devuelto", "+${sale.totalUnits} u", BadgeTone.SUCCESS),
                ImpactRow(
                    if (sale.paymentChannel == PaymentChannel.EFECTIVO) "Efectivo revertido" else "Transferencia revertida",
                    "-${Formatters.formatCup(sale.total, dec)}",
                    BadgeTone.ERROR,
                ),
                ImpactRow("Margen ajustado", "-${Formatters.formatCup(sale.margin, dec)}", BadgeTone.WARNING),
            ),
            confirmLabel = "Anular ticket",
            onConfirm = {
                val id = sale.id
                pendingCancelSale = null
                onCancelSale(id)
            },
            onDismiss = { pendingCancelSale = null },
        )
    }
}

@Composable
private fun CashRow(label: String, value: String, valueColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
    }
}
