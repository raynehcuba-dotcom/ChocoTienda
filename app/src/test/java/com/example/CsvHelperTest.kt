package com.example

import com.example.data.CsvEntity
import com.example.data.CsvHelper
import com.example.data.PaymentChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvHelperTest {

    @Test
    fun `parseMaterials handles quoted fields bom and valid rows`() {
        val csv = """
            ${'\uFEFF'}codigo,nombre,unidad,existencia,stock_minimo,costo_promedio
            "MP-020","Chocolate 70%, origen Baracoa",g,1200,500,2.50
            MP-021,Azúcar refino,g,3000,1000,0.40
        """.trimIndent()

        val (_, rows, errors) = CsvHelper.parseMaterials(csv)
        assertEquals(0, errors.size)
        assertEquals(2, rows.size)
        assertEquals("MP-020", rows[0].code)
        assertEquals("Chocolate 70%, origen Baracoa", rows[0].name)
        assertEquals(1200.0, rows[0].stock, 0.001)
        assertEquals(2.50, rows[0].avgCost, 0.001)
    }

    @Test
    fun `parseSuppliers detects semicolon delimiter and booleans`() {
        val csv = """
            Nombre;Contacto;Teléfono;Activo
            Cacao del Este;Ana Pérez;555-0192;sí
            Envases Sur;Luis Gómez;555-0188;no
        """.trimIndent()

        val (_, rows, errors) = CsvHelper.parseSuppliers(csv)
        assertEquals(0, errors.size)
        assertEquals(2, rows.size)
        assertTrue(rows[0].active)
        assertEquals(false, rows[1].active)
    }

    @Test
    fun `parsePurchases reports invalid rows and maps payment channel`() {
        val csv = """
            proveedor,materia_prima,unidad,cantidad,importe_cup,pago
            AgroCacao,Manteca de cacao,g,500,2500,Transferencia
            AgroCacao,Leche en polvo,g,0,1200,Efectivo
        """.trimIndent()

        val preview = CsvHelper.preview(CsvEntity.PURCHASES, csv)
        assertEquals(2, preview.totalRows)
        assertEquals(1, preview.validRows)
        assertEquals(1, preview.errors.size)

        val (_, rows, _) = CsvHelper.parsePurchases(csv)
        assertEquals(PaymentChannel.TRANSFERENCIA, rows.first().paymentChannel)
    }
}
