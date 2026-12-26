package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BackupRecordEntity
import com.example.data.CsvEntity
import com.example.data.CsvHelper
import com.example.data.CsvImportSummary
import com.example.data.CsvPreviewResult
import com.example.data.Formatters
import com.example.ui.components.AtelierCard
import com.example.ui.components.AtelierDropdown
import com.example.ui.components.AtelierFilterChipRow
import com.example.ui.components.AtelierSearchField
import com.example.ui.components.AtelierSecondaryButton
import com.example.ui.components.AtelierTextField
import com.example.ui.components.BadgeTone
import com.example.ui.components.CaramelPrimaryButton
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.EspressoHighlightCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedTabBar
import com.example.ui.components.StatusPill
import com.example.ui.navigation.ChocoUiState
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.chocoColors

@Composable
fun DatosAuditoriaScreen(
    state: ChocoUiState,
    isWide: Boolean,
    onCreateBackup: () -> Unit,
    onShareBackup: (String) -> Unit,
    onRestoreLocalBackup: (String) -> Unit,
    onRestoreExternalBackup: (Uri) -> Unit,
    onExportCsv: (CsvEntity) -> Unit,
    onImportCsv: (CsvEntity, String, (CsvImportSummary) -> Unit) -> Unit,
    onSaveSettings: (decimals: Int, allowDiscounts: Boolean) -> Unit,
    onClearAllData: (onSuccess: () -> Unit) -> Unit,
    onLoadDemoData: () -> Unit,
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }

    // CSV Import State
    var importEntity by remember { mutableStateOf(CsvEntity.MATERIALS) }
    var rawCsvText by remember { mutableStateOf("") }
    var importPreview by remember { mutableStateOf<CsvPreviewResult?>(null) }
    var lastImportSummary by remember { mutableStateOf<CsvImportSummary?>(null) }
    var csvLoadError by remember { mutableStateOf<String?>(null) }

    // Backup Restore Confirmation State
    var pendingLocalRestore by remember { mutableStateOf<BackupRecordEntity?>(null) }
    var pendingExternalRestoreUri by remember { mutableStateOf<Uri?>(null) }

    // Settings & Reset
    var decimals by remember(state.settings.decimals) { mutableIntStateOf(state.settings.decimals) }
    var allowDiscounts by remember(state.settings.allowDiscounts) { mutableStateOf(state.settings.allowDiscounts) }
    var resetConfirm by remember { mutableStateOf("") }

    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            csvLoadError = null
            lastImportSummary = null
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("No se pudo leer el archivo.")
            }.onSuccess { content ->
                rawCsvText = content
                importPreview = CsvHelper.preview(importEntity, content)
            }.onFailure { err ->
                csvLoadError = "No se pudo abrir el CSV: ${err.message ?: "error de lectura"}"
                rawCsvText = ""
                importPreview = null
            }
        }
    }

    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingExternalRestoreUri = uri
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
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                SegmentedTabBar(
                    tabs = listOf("Respaldo", "Reportes CSV", "Importar CSV", "Config. y auditoría"),
                    selectedIndex = activeTab,
                    onSelected = { activeTab = it },
                )
            }
        }

        when (activeTab) {
            // TAB 1: RESPALDO Y RESTAURACIÓN
            0 -> {
                item {
                    val downloadCard: @Composable (Modifier) -> Unit = { mod ->
                        EspressoHighlightCard(modifier = mod, contentPadding = PaddingValues(20.dp)) {
                            Text("RESPALDAR / RESTAURAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chocoColors.accentBright)
                            Text("COPIA DE SEGURIDAD SQLITE", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                "Exporta una copia completa de la base de datos o restaura un archivo .db guardado anteriormente. Antes de restaurar se crea un respaldo automático.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            )
                            CaramelPrimaryButton(
                                text = "Compartir último respaldo",
                                onClick = {
                                    state.backups.firstOrNull()?.let { onShareBackup(it.fileName) } ?: onCreateBackup()
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "share_latest_backup_button",
                            )
                            AtelierSecondaryButton(
                                text = "Restaurar desde archivo .db",
                                onClick = { backupPicker.launch(arrayOf("application/octet-stream", "application/x-sqlite3", "*/*")) },
                                textColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "restore_external_backup_button",
                            )
                        }
                    }

                    val autoBackupsCard: @Composable (Modifier) -> Unit = { mod ->
                        AtelierCard(modifier = mod) {
                            Text("RESPALDO AUTOMÁTICO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text("COPIAS LOCALES DISPONIBLES", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "Se crea una copia al iniciar la app y antes de vaciar o restaurar datos. Toca una copia para restaurarla o compartirla.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.backups.isEmpty()) {
                                EmptyLedgerState("Aún no hay copias registradas.")
                            } else {
                                Column {
                                    state.backups.take(6).forEachIndexed { idx, b ->
                                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    Formatters.formatBackupStamp(b.createdAtMillis),
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    Formatters.formatFileSize(b.sizeBytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (idx == 0) MaterialTheme.chocoColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable { pendingLocalRestore = b }
                                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                                        .testTag("restore_backup_${b.id}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Restore,
                                                        contentDescription = "Restaurar respaldo",
                                                        tint = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Text(
                                                        "Restaurar",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary,
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable { onShareBackup(b.fileName) }
                                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                                        .testTag("share_backup_${b.id}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Share,
                                                        contentDescription = "Compartir respaldo",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            AtelierSecondaryButton(
                                text = "Crear respaldo ahora",
                                onClick = onCreateBackup,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "create_backup_button",
                            )
                        }
                    }

                    if (isWide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                            downloadCard(Modifier.weight(1f))
                            autoBackupsCard(Modifier.weight(1.25f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            downloadCard(Modifier)
                            autoBackupsCard(Modifier)
                        }
                    }
                }

                item {
                    AuditLogCard(state)
                }
            }

            // TAB 2: REPORTES CSV
            1 -> {
                val reports = listOf(
                    Triple(CsvEntity.SUPPLIERS, "DIRECTORIO", "Listado de proveedores y su estado de activación."),
                    Triple(CsvEntity.PURCHASES, "COMPRAS", "Compras, proveedor, materia prima, cantidades y precios."),
                    Triple(CsvEntity.MATERIALS, "INVENTARIO", "Existencia, stock mínimo, costo promedio y valor en inventario."),
                    Triple(CsvEntity.PRODUCTS, "INVENTARIO", "Existencia, costo unitario, precio de venta y valor en stock."),
                    Triple(CsvEntity.SALES, "VENTAS", "Detalle de cada venta con fecha, forma de pago, producto y totales."),
                    Triple(CsvEntity.BATCHES, "PRODUCCIÓN", "Historial de lotes con rendimientos, costos y costo unitario."),
                )
                item {
                    val cols = if (isWide) 3 else 1
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        reports.chunked(cols).forEach { chunk ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                chunk.forEach { (entity, kicker, desc) ->
                                    AtelierCard(modifier = Modifier.weight(1f)) {
                                        Text(kicker, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                        Text(entity.label.uppercase(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        CaramelPrimaryButton(
                                            text = "Exportar ${entity.label.lowercase()}",
                                            onClick = { onExportCsv(entity) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TAB 3: IMPORTAR CSV (COMPLETO CON VALIDACIÓN)
            2 -> {
                item {
                    AtelierCard {
                        SectionHeader("Importación CSV", "Importar datos desde CSV")
                        Text(
                            "Admite archivos separados por coma (,) o punto y coma (;) con los encabezados exportados desde ChocoTienda. Los registros con código o nombre existente se actualizan automáticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val expectedColsHint = when (importEntity) {
                            CsvEntity.MATERIALS -> "Columnas esperadas: codigo, nombre, unidad, existencia, stock_minimo, costo_promedio"
                            CsvEntity.SUPPLIERS -> "Columnas esperadas: nombre, contacto, telefono, activo"
                            CsvEntity.PRODUCTS -> "Columnas esperadas: codigo, nombre, existencia, costo_promedio, precio_venta, activo"
                            CsvEntity.PURCHASES -> "Columnas esperadas: proveedor, materia_prima, unidad, cantidad, importe_cup, pago"
                            else -> ""
                        }
                        AtelierDropdown(
                            label = "Tipo de datos",
                            selectedText = importEntity.label,
                            options = listOf(CsvEntity.MATERIALS, CsvEntity.SUPPLIERS, CsvEntity.PRODUCTS, CsvEntity.PURCHASES),
                            optionLabel = { it.label },
                            onOptionSelected = { selected ->
                                importEntity = selected
                                lastImportSummary = null
                                if (rawCsvText.isNotBlank()) {
                                    importPreview = CsvHelper.preview(selected, rawCsvText)
                                }
                            },
                        )
                        if (expectedColsHint.isNotEmpty()) {
                            Text(expectedColsHint, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AtelierSecondaryButton(
                            text = "Seleccionar archivo CSV",
                            onClick = { csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pick_csv_button",
                        )

                        csvLoadError?.let { err ->
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                            }
                        }

                        importPreview?.let { preview ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill("${preview.validRows} válidas", if (preview.validRows > 0) BadgeTone.SUCCESS else BadgeTone.WARNING)
                                StatusPill("${preview.totalRows} filas", BadgeTone.NEUTRAL)
                                if (preview.errors.isNotEmpty()) {
                                    StatusPill("${preview.errors.size} con error", BadgeTone.ERROR)
                                }
                            }
                            if (preview.sampleRows.isNotEmpty()) {
                                Text("VISTA PREVIA (${preview.sampleRows.size} LÍNEAS)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    preview.sampleRows.forEach { line ->
                                        Text(line, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                            if (preview.errors.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.small)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text("OBSERVACIONES DE VALIDACIÓN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                    preview.errors.take(5).forEach { e ->
                                        Text("Fila ${e.rowNumber}: ${e.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                    }
                                }
                            }
                            CaramelPrimaryButton(
                                text = "Importar ${preview.validRows} registro(s)",
                                enabled = preview.validRows > 0,
                                onClick = {
                                    onImportCsv(importEntity, rawCsvText) { summary ->
                                        lastImportSummary = summary
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "confirm_csv_import_button",
                            )
                        }

                        lastImportSummary?.let { summary ->
                            Surface(
                                color = MaterialTheme.chocoColors.successContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "IMPORTACIÓN COMPLETADA (${summary.entity.label.uppercase()})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.chocoColors.onSuccessContainer,
                                    )
                                    Text(
                                        "${summary.inserted} creados · ${summary.updated} actualizados · ${summary.skipped} omitidos",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.chocoColors.onSuccessContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TAB 4: CONFIGURACIÓN Y AUDITORÍA
            3 -> {
                item {
                    val settingsCard: @Composable (Modifier) -> Unit = { mod ->
                        AtelierCard(modifier = mod) {
                            SectionHeader("General", "Configuración del punto de venta")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AtelierDropdown(
                                    label = "Decimales",
                                    selectedText = if (decimals == 2) "2 decimales" else "0 decimales",
                                    options = listOf(2, 0),
                                    optionLabel = { "$it decimales" },
                                    onOptionSelected = { decimals = it },
                                    modifier = Modifier.weight(1f),
                                )
                                AtelierDropdown(
                                    label = "Permitir descuentos",
                                    selectedText = if (allowDiscounts) "Sí" else "No",
                                    options = listOf(true, false),
                                    optionLabel = { if (it) "Sí" else "No" },
                                    onOptionSelected = { allowDiscounts = it },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            CaramelPrimaryButton(
                                text = "Guardar configuración",
                                onClick = { onSaveSettings(decimals, allowDiscounts) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    val resetCard: @Composable (Modifier) -> Unit = { mod ->
                        AtelierCard(modifier = mod) {
                            Text("ACCIÓN DESTRUCTIVA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            Text("VACIAR BASE DE DATOS", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "Se eliminarán todos los datos. Antes se creará un respaldo automático; luego podrás restaurar datos de demostración.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            AtelierTextField(
                                label = "Escribe VACIAR para habilitar",
                                value = resetConfirm,
                                onValueChange = { resetConfirm = it },
                                placeholder = "VACIAR",
                                isMono = true,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AtelierSecondaryButton(
                                    text = "Cargar demo",
                                    onClick = onLoadDemoData,
                                    modifier = Modifier.weight(1f),
                                )
                                CaramelPrimaryButton(
                                    text = "Vaciar base",
                                    enabled = resetConfirm.trim().equals("VACIAR", ignoreCase = true),
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                    onClick = { onClearAllData { resetConfirm = "" } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    if (isWide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                            settingsCard(Modifier.weight(1f))
                            resetCard(Modifier.weight(1f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            settingsCard(Modifier)
                            resetCard(Modifier)
                        }
                    }
                }
                item { AuditLogCard(state) }
            }
        }
    }

    pendingLocalRestore?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingLocalRestore = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.large,
            title = { Text("RESTAURAR RESPALDO", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary) },
            text = {
                Text(
                    "Se reemplazará la base actual por la copia del ${Formatters.formatBackupStamp(target.createdAtMillis)} (${Formatters.formatFileSize(target.sizeBytes)}). Se guardará primero una copia de seguridad automática.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                CaramelPrimaryButton(
                    text = "Restaurar ahora",
                    onClick = {
                        val fileName = target.fileName
                        pendingLocalRestore = null
                        onRestoreLocalBackup(fileName)
                    },
                )
            },
            dismissButton = {
                AtelierSecondaryButton(text = "Cancelar", onClick = { pendingLocalRestore = null })
            },
        )
    }

    pendingExternalRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingExternalRestoreUri = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.large,
            title = { Text("RESTAURAR ARCHIVO EXTERNO", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary) },
            text = {
                Text(
                    "Se validará que el archivo seleccionado sea una base SQLite válida de ChocoTienda y reemplazará los datos actuales. Primero se creará una copia automática.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                CaramelPrimaryButton(
                    text = "Validar y restaurar",
                    onClick = {
                        val selected = uri
                        pendingExternalRestoreUri = null
                        onRestoreExternalBackup(selected)
                    },
                )
            },
            dismissButton = {
                AtelierSecondaryButton(text = "Cancelar", onClick = { pendingExternalRestoreUri = null })
            },
        )
    }
}

@Composable
private fun AuditLogCard(state: ChocoUiState) {
    var search by remember { mutableStateOf("") }
    var selectedModule by remember { mutableStateOf("Todos") }

    val modules = remember(state.auditLogs) {
        listOf("Todos") + state.auditLogs.map { it.module }.distinct().sorted()
    }
    val filteredLogs = remember(state.auditLogs, search, selectedModule) {
        val q = search.trim().lowercase()
        state.auditLogs.filter { log ->
            val matchMod = selectedModule == "Todos" || log.module == selectedModule
            val matchQ = q.isEmpty() ||
                log.detail.lowercase().contains(q) ||
                log.action.lowercase().contains(q) ||
                log.module.lowercase().contains(q)
            matchMod && matchQ
        }
    }

    AtelierCard {
        SectionHeader(
            kicker = "Trazabilidad del sistema",
            title = "Registro reciente de auditoría",
            trailing = { Text("${filteredLogs.size} EVENTOS", style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        )
        AtelierSearchField(
            value = search,
            onValueChange = { search = it },
            placeholder = "Buscar acción, módulo o detalle...",
            testTag = "audit_search_input",
        )
        if (modules.size > 2) {
            AtelierFilterChipRow(
                items = modules,
                selected = selectedModule,
                label = { it },
                onSelect = { selectedModule = it },
            )
        }
        if (filteredLogs.isEmpty()) {
            EmptyLedgerState("Sin eventos de auditoría con ese filtro.")
        } else {
            Column {
                filteredLogs.take(25).forEachIndexed { idx, log ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(Formatters.formatShortDateTime(log.createdAtMillis), style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(log.module, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(log.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                        val tone = when {
                            log.action.contains("Anula", ignoreCase = true) || log.action.contains("vaciada", ignoreCase = true) -> BadgeTone.ERROR
                            log.module == "Respaldo" || log.module == "Caja" -> BadgeTone.SECONDARY
                            else -> BadgeTone.SUCCESS
                        }
                        StatusPill(log.action, tone)
                    }
                }
            }
        }
    }
}
