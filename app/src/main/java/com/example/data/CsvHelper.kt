package com.example.data

import java.text.Normalizer
import java.util.Locale

data class CsvRowError(
    val rowNumber: Int,
    val message: String,
)

data class CsvImportSummary(
    val entity: CsvEntity,
    val inserted: Int,
    val updated: Int,
    val skipped: Int,
    val errors: List<CsvRowError> = emptyList(),
)

data class ParsedMaterialRow(
    val code: String,
    val name: String,
    val unit: String,
    val stock: Double,
    val minStock: Double,
    val avgCost: Double,
)

data class ParsedSupplierRow(
    val name: String,
    val contact: String,
    val phone: String,
    val active: Boolean,
)

data class ParsedProductRow(
    val code: String,
    val name: String,
    val stock: Double,
    val avgCost: Double,
    val salePrice: Double,
    val active: Boolean,
)

data class ParsedPurchaseRow(
    val dateMillis: Long,
    val supplierName: String,
    val materialName: String,
    val unit: String,
    val quantity: Double,
    val totalAmount: Double,
    val paymentChannel: String,
)

data class CsvPreviewResult(
    val entity: CsvEntity,
    val headers: List<String>,
    val totalRows: Int,
    val validRows: Int,
    val errors: List<CsvRowError>,
    val sampleRows: List<String>,
)

object CsvHelper {

    fun stripBom(input: String): String =
        if (input.startsWith('\uFEFF')) input.substring(1) else input

    fun detectDelimiter(headerLine: String): Char {
        val commas = headerLine.count { it == ',' }
        val semis = headerLine.count { it == ';' }
        return if (semis > commas) ';' else ','
    }

    fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.setLength(0)
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString().trim())
        return result
    }

    fun normalizeHeader(raw: String): String {
        val noBom = stripBom(raw).trim().lowercase(Locale.ROOT)
        val decomposed = Normalizer.normalize(noBom, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
    }

    fun parseNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
            .replace("CUP", "", ignoreCase = true)
            .replace("$", "")
            .replace(" ", "")
        // Handle comma decimal vs thousands separator
        val normalized = when {
            cleaned.contains(',') && cleaned.contains('.') -> {
                if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                    cleaned.replace(".", "").replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            cleaned.contains(',') -> cleaned.replace(',', '.')
            else -> cleaned
        }
        return normalized.toDoubleOrNull()
    }

    fun parseBoolean(raw: String?, default: Boolean = true): Boolean {
        if (raw.isNullOrBlank()) return default
        return when (raw.trim().lowercase(Locale.ROOT)) {
            "true", "1", "si", "sí", "yes", "activo", "activa" -> true
            "false", "0", "no", "inactivo", "inactiva" -> false
            else -> default
        }
    }

    fun parseCsvTable(csvText: String): Pair<List<String>, List<Pair<Int, List<String>>>> {
        val lines = stripBom(csvText)
            .lines()
            .mapIndexed { idx, line -> idx + 1 to line }
            .filter { it.second.isNotBlank() }
        if (lines.isEmpty()) return emptyList<String>() to emptyList()
        val delimiter = detectDelimiter(lines.first().second)
        val headers = parseCsvLine(lines.first().second, delimiter).map { normalizeHeader(it) }
        val rows = lines.drop(1).map { (lineNum, line) -> lineNum to parseCsvLine(line, delimiter) }
        return headers to rows
    }

    private fun Map<String, Int>.findCol(vararg aliases: String): Int? =
        aliases.firstNotNullOfOrNull { this[it] }

    private fun List<String>.valueAt(index: Int?): String? =
        if (index != null && index in indices) this[index] else null

    fun parseMaterials(csvText: String): Triple<List<String>, List<ParsedMaterialRow>, List<CsvRowError>> {
        val (headers, rows) = parseCsvTable(csvText)
        val idx = headers.withIndex().associate { it.value to it.index }
        val codeCol = idx.findCol("codigo", "code", "cod")
        val nameCol = idx.findCol("nombre", "name", "insumo", "materia_prima")
        val unitCol = idx.findCol("unidad", "unit", "um")
        val stockCol = idx.findCol("existencia", "stock", "cantidad")
        val minCol = idx.findCol("stock_minimo", "min_stock", "minimo")
        val avgCol = idx.findCol("costo_promedio", "avg_cost", "costo", "costo_unitario")

        val errors = mutableListOf<CsvRowError>()
        if (nameCol == null) {
            return Triple(headers, emptyList(), listOf(CsvRowError(1, "Falta la columna 'nombre'.")))
        }
        val parsed = mutableListOf<ParsedMaterialRow>()
        for ((rowNum, cols) in rows) {
            val name = cols.valueAt(nameCol).orEmpty().trim()
            if (name.isEmpty()) {
                errors.add(CsvRowError(rowNum, "Nombre vacío."))
                continue
            }
            val rawCode = cols.valueAt(codeCol).orEmpty().trim().uppercase(Locale.US)
            val code = rawCode.ifEmpty { "MP-CSV-$rowNum" }
            val unit = cols.valueAt(unitCol).orEmpty().trim().lowercase(Locale.ROOT).ifEmpty { "g" }
            val stock = (parseNumber(cols.valueAt(stockCol)) ?: 0.0).coerceAtLeast(0.0)
            val minStock = (parseNumber(cols.valueAt(minCol)) ?: 0.0).coerceAtLeast(0.0)
            val avgCost = (parseNumber(cols.valueAt(avgCol)) ?: 0.0).coerceAtLeast(0.0)
            parsed.add(ParsedMaterialRow(code, name, unit, stock, minStock, avgCost))
        }
        return Triple(headers, parsed, errors)
    }

    fun parseSuppliers(csvText: String): Triple<List<String>, List<ParsedSupplierRow>, List<CsvRowError>> {
        val (headers, rows) = parseCsvTable(csvText)
        val idx = headers.withIndex().associate { it.value to it.index }
        val nameCol = idx.findCol("nombre", "name", "proveedor")
        val contactCol = idx.findCol("contacto", "contact")
        val phoneCol = idx.findCol("telefono", "phone", "tel")
        val activeCol = idx.findCol("activo", "active", "estado")

        val errors = mutableListOf<CsvRowError>()
        if (nameCol == null) {
            return Triple(headers, emptyList(), listOf(CsvRowError(1, "Falta la columna 'nombre'.")))
        }
        val parsed = mutableListOf<ParsedSupplierRow>()
        for ((rowNum, cols) in rows) {
            val name = cols.valueAt(nameCol).orEmpty().trim()
            if (name.isEmpty()) {
                errors.add(CsvRowError(rowNum, "Nombre vacío."))
                continue
            }
            parsed.add(
                ParsedSupplierRow(
                    name = name,
                    contact = cols.valueAt(contactCol).orEmpty().trim(),
                    phone = cols.valueAt(phoneCol).orEmpty().trim(),
                    active = parseBoolean(cols.valueAt(activeCol), true),
                ),
            )
        }
        return Triple(headers, parsed, errors)
    }

    fun parseProducts(csvText: String): Triple<List<String>, List<ParsedProductRow>, List<CsvRowError>> {
        val (headers, rows) = parseCsvTable(csvText)
        val idx = headers.withIndex().associate { it.value to it.index }
        val codeCol = idx.findCol("codigo", "code", "cod")
        val nameCol = idx.findCol("nombre", "name", "producto")
        val stockCol = idx.findCol("existencia", "stock", "cantidad")
        val avgCol = idx.findCol("costo_promedio", "avg_cost", "costo", "costo_unitario")
        val priceCol = idx.findCol("precio_venta", "sale_price", "precio")
        val activeCol = idx.findCol("activo", "active", "estado")

        val errors = mutableListOf<CsvRowError>()
        if (nameCol == null) {
            return Triple(headers, emptyList(), listOf(CsvRowError(1, "Falta la columna 'nombre'.")))
        }
        val parsed = mutableListOf<ParsedProductRow>()
        for ((rowNum, cols) in rows) {
            val name = cols.valueAt(nameCol).orEmpty().trim()
            if (name.isEmpty()) {
                errors.add(CsvRowError(rowNum, "Nombre vacío."))
                continue
            }
            val code = cols.valueAt(codeCol).orEmpty().trim().uppercase(Locale.US).ifEmpty { "PT-CSV-$rowNum" }
            val stock = (parseNumber(cols.valueAt(stockCol)) ?: 0.0).coerceAtLeast(0.0)
            val avgCost = (parseNumber(cols.valueAt(avgCol)) ?: 0.0).coerceAtLeast(0.0)
            val salePrice = (parseNumber(cols.valueAt(priceCol)) ?: 0.0).coerceAtLeast(0.0)
            val active = parseBoolean(cols.valueAt(activeCol), true)
            parsed.add(ParsedProductRow(code, name, stock, avgCost, salePrice, active))
        }
        return Triple(headers, parsed, errors)
    }

    fun parsePurchases(csvText: String): Triple<List<String>, List<ParsedPurchaseRow>, List<CsvRowError>> {
        val (headers, rows) = parseCsvTable(csvText)
        val idx = headers.withIndex().associate { it.value to it.index }
        val supCol = idx.findCol("proveedor", "supplier")
        val matCol = idx.findCol("materia_prima", "insumo", "material", "nombre")
        val unitCol = idx.findCol("unidad", "unit")
        val qtyCol = idx.findCol("cantidad", "qty", "quantity")
        val totalCol = idx.findCol("importe_cup", "importe", "total", "total_amount", "monto")
        val payCol = idx.findCol("pago", "payment", "forma_pago", "payment_channel")

        val errors = mutableListOf<CsvRowError>()
        if (matCol == null || qtyCol == null || totalCol == null) {
            return Triple(headers, emptyList(), listOf(CsvRowError(1, "Requiere columnas 'materia_prima', 'cantidad' e 'importe_cup'.")))
        }
        val parsed = mutableListOf<ParsedPurchaseRow>()
        val now = System.currentTimeMillis()
        for ((rowNum, cols) in rows) {
            val matName = cols.valueAt(matCol).orEmpty().trim()
            val qty = parseNumber(cols.valueAt(qtyCol))
            val total = parseNumber(cols.valueAt(totalCol))
            if (matName.isEmpty() || qty == null || qty <= 0 || total == null || total <= 0) {
                errors.add(CsvRowError(rowNum, "Falta insumo o cantidad/importe inválido."))
                continue
            }
            val supName = cols.valueAt(supCol).orEmpty().trim().ifEmpty { "Proveedor general" }
            val unit = cols.valueAt(unitCol).orEmpty().trim().lowercase(Locale.ROOT).ifEmpty { "g" }
            val payRaw = cols.valueAt(payCol).orEmpty().trim().uppercase(Locale.US)
            val channel = if (payRaw.contains("TRANSF")) PaymentChannel.TRANSFERENCIA else PaymentChannel.EFECTIVO
            parsed.add(ParsedPurchaseRow(now, supName, matName, unit, qty, total, channel))
        }
        return Triple(headers, parsed, errors)
    }

    fun preview(entity: CsvEntity, csvText: String): CsvPreviewResult {
        val rawLines = stripBom(csvText).lines().filter { it.isNotBlank() }
        val totalDataRows = (rawLines.size - 1).coerceAtLeast(0)
        val (headers, validCount, errors) = when (entity) {
            CsvEntity.MATERIALS -> {
                val (h, p, e) = parseMaterials(csvText)
                Triple(h, p.size, e)
            }
            CsvEntity.SUPPLIERS -> {
                val (h, p, e) = parseSuppliers(csvText)
                Triple(h, p.size, e)
            }
            CsvEntity.PRODUCTS -> {
                val (h, p, e) = parseProducts(csvText)
                Triple(h, p.size, e)
            }
            CsvEntity.PURCHASES -> {
                val (h, p, e) = parsePurchases(csvText)
                Triple(h, p.size, e)
            }
            else -> Triple(emptyList(), 0, listOf(CsvRowError(1, "Tipo no soportado para importación.")))
        }
        return CsvPreviewResult(
            entity = entity,
            headers = headers,
            totalRows = totalDataRows,
            validRows = validCount,
            errors = errors,
            sampleRows = rawLines.take(6),
        )
    }
}
