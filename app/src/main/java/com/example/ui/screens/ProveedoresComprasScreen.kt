package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.PaymentChannel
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

private enum class PurchaseListFilter(val label: String) {
    ALL("Todas"),
    CASH("Efectivo"),
    TRANSFER("Transferencia"),
}

@Composable
fun ProveedoresComprasScreen(
    state: ChocoUiState,
    isWide: Boolean,
    onAddSupplier: (name: String, contact: String, phone: String, onSuccess: () -> Unit) -> Unit,
    onRegisterPurchase: (
        supplierId: Long,
        materialId: Long,
        quantity: Double,
        totalAmount: Double,
        paymentChannel: String,
        dateMillis: Long,
        onSuccess: () -> Unit,
    ) -> Unit,
) {
    val dec = state.settings.decimals
    var supName by remember { mutableStateOf("") }
    var supContact by remember { mutableStateOf("") }
    var supPhone by remember { mutableStateOf("") }

    var selectedSupplierId by remember { mutableStateOf<Long?>(null) }
    var selectedMaterialId by remember { mutableStateOf<Long?>(null) }
    var qtyText by remember { mutableStateOf("2500") }
    var totalText by remember { mutableStateOf("4500") }
    var paymentChannel by remember { mutableStateOf(PaymentChannel.EFECTIVO) }
    var purchaseSearch by remember { mutableStateOf("") }
    var purchaseFilter by remember { mutableStateOf(PurchaseListFilter.ALL) }

    LaunchedEffect(state.suppliers) {
        if (selectedSupplierId == null && state.suppliers.isNotEmpty()) {
            selectedSupplierId = state.suppliers.first().id
        }
    }
    LaunchedEffect(state.materials) {
        if (selectedMaterialId == null && state.materials.isNotEmpty()) {
            selectedMaterialId = state.materials.firstOrNull { it.code == "MP-004" }?.id ?: state.materials.first().id
        }
    }

    val selectedSupplier = state.suppliers.firstOrNull { it.id == selectedSupplierId }
    val selectedMaterial = state.materials.firstOrNull { it.id == selectedMaterialId }
    val qtyVal = qtyText.toDoubleOrNull() ?: 0.0
    val totalVal = totalText.toDoubleOrNull() ?: 0.0
    val unitCost = if (qtyVal > 0 && totalVal > 0) totalVal / qtyVal else 0.0

    val filteredPurchases = remember(state.purchases, purchaseSearch, purchaseFilter) {
        val q = purchaseSearch.trim().lowercase()
        state.purchases.filter { p ->
            val matchQ = q.isEmpty() ||
                p.materialName.lowercase().contains(q) ||
                p.supplierName.lowercase().contains(q)
            val matchF = when (purchaseFilter) {
                PurchaseListFilter.ALL -> true
                PurchaseListFilter.CASH -> p.paymentChannel == PaymentChannel.EFECTIVO
                PurchaseListFilter.TRANSFER -> p.paymentChannel == PaymentChannel.TRANSFERENCIA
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
                text = "Registra proveedores y entradas de insumos para actualizar automáticamente el stock y el costo promedio.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            val suppliersCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Directorio",
                        title = "Proveedores",
                        trailing = { CountBadge(state.suppliers.size) },
                    )
                    AtelierTextField(
                        label = "Nombre del proveedor",
                        value = supName,
                        onValueChange = { supName = it },
                        placeholder = "Distribuidora de cacao",
                        testTag = "supplier_name_input",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierTextField(
                            label = "Contacto",
                            value = supContact,
                            onValueChange = { supContact = it },
                            placeholder = "Opcional",
                            modifier = Modifier.weight(1f),
                        )
                        AtelierTextField(
                            label = "Teléfono",
                            value = supPhone,
                            onValueChange = { supPhone = it },
                            placeholder = "Opcional",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AtelierSecondaryButton(
                        text = "Guardar proveedor",
                        onClick = {
                            onAddSupplier(supName, supContact, supPhone) {
                                supName = ""
                                supContact = ""
                                supPhone = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "save_supplier_button",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "CONTACTOS REGISTRADOS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.suppliers.isEmpty()) {
                        EmptyLedgerState("Sin proveedores registrados.")
                    } else {
                        Column {
                            state.suppliers.forEachIndexed { idx, s ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                        val contactLine = listOf(s.contact, s.phone).filter { it.isNotBlank() }.joinToString(" · ")
                                        if (contactLine.isNotEmpty()) {
                                            Text(contactLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    StatusPill("Activo", BadgeTone.SUCCESS)
                                }
                            }
                        }
                    }
                }
            }

            val purchaseCard: @Composable (Modifier) -> Unit = { mod ->
                AtelierCard(modifier = mod) {
                    SectionHeader(
                        kicker = "Entrada de inventario",
                        title = "Registrar compra",
                        trailing = {
                            Text(
                                Formatters.formatDateOnly(System.currentTimeMillis()),
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierDropdown(
                            label = "Proveedor",
                            selectedText = selectedSupplier?.name.orEmpty(),
                            options = state.suppliers,
                            optionLabel = { it.name },
                            onOptionSelected = { selectedSupplierId = it.id },
                            modifier = Modifier.weight(1f),
                        )
                        AtelierDropdown(
                            label = "Materia prima",
                            selectedText = selectedMaterial?.let { "${it.name} (${it.unit})" }.orEmpty(),
                            options = state.materials,
                            optionLabel = { "${it.name} (${it.unit})" },
                            onOptionSelected = { selectedMaterialId = it.id },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierTextField(
                            label = "Cantidad",
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            isNumeric = true,
                            modifier = Modifier.weight(1f),
                            testTag = "purchase_qty_input",
                        )
                        AtelierTextField(
                            label = "Importe (CUP)",
                            value = totalText,
                            onValueChange = { totalText = it },
                            isNumeric = true,
                            modifier = Modifier.weight(1f),
                            testTag = "purchase_total_input",
                        )
                    }
                    AtelierDropdown(
                        label = "Forma de pago",
                        selectedText = if (paymentChannel == PaymentChannel.EFECTIVO) "Efectivo" else "Transferencia",
                        options = listOf(PaymentChannel.EFECTIVO, PaymentChannel.TRANSFERENCIA),
                        optionLabel = { if (it == PaymentChannel.EFECTIVO) "Efectivo" else "Transferencia" },
                        onOptionSelected = { paymentChannel = it },
                    )
                    Text(
                        text = "Las compras pagadas en efectivo se descuentan automáticamente del saldo disponible de caja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    EspressoHighlightCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    "COSTO UNITARIO CALCULADO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.chocoColors.accentBright,
                                )
                                Text(
                                    "Importe total ÷ cantidad",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }
                            Text(
                                text = "${Formatters.formatCup(unitCost, dec)} / ${selectedMaterial?.unit ?: "u"}",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.chocoColors.accentBright,
                            )
                        }
                    }
                    CaramelPrimaryButton(
                        text = "Registrar entrada",
                        onClick = {
                            val sid = selectedSupplier?.id ?: return@CaramelPrimaryButton
                            val mid = selectedMaterial?.id ?: return@CaramelPrimaryButton
                            onRegisterPurchase(sid, mid, qtyVal, totalVal, paymentChannel, System.currentTimeMillis()) {
                                qtyText = ""
                                totalText = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "register_purchase_button",
                    )
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    suppliersCard(Modifier.weight(1f))
                    purchaseCard(Modifier.weight(1.35f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    purchaseCard(Modifier)
                    suppliersCard(Modifier)
                }
            }
        }

        // History Card
        item {
            AtelierCard {
                SectionHeader(
                    kicker = "Registro",
                    title = "Historial de compras",
                    trailing = { CountBadge(filteredPurchases.size) },
                )
                AtelierSearchField(
                    value = purchaseSearch,
                    onValueChange = { purchaseSearch = it },
                    placeholder = "Buscar proveedor o insumo...",
                    testTag = "purchase_search_input",
                )
                AtelierFilterChipRow(
                    items = PurchaseListFilter.entries,
                    selected = purchaseFilter,
                    label = { it.label },
                    onSelect = { purchaseFilter = it },
                )
                if (filteredPurchases.isEmpty()) {
                    EmptyLedgerState("No hay compras con ese filtro.")
                } else {
                    Column {
                        filteredPurchases.forEachIndexed { idx, p ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "${Formatters.formatDateOnly(p.dateMillis)} · ${p.supplierName}",
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(p.materialName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        "${Formatters.formatQuantity(p.quantity, p.unit)} · ${if (p.paymentChannel == PaymentChannel.EFECTIVO) "Efectivo" else "Transferencia"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(Formatters.formatCup(p.totalAmount, dec), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    StatusPill("Registrada", BadgeTone.SUCCESS)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
