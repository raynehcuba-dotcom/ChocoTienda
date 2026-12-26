package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Factory
import androidx.compose.material.icons.outlined.Inventory
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Factory
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class NavSection(val title: String) {
    GENERAL("GENERAL"),
    INVENTARIO("INVENTARIO Y ABASTO"),
    OBRADOR("OBRADOR"),
    COMERCIAL("COMERCIAL Y CAJA"),
    SISTEMA("SISTEMA"),
}

enum class AppDestination(
    val route: String,
    val label: String,
    val shortLabel: String,
    val headerTitle: String,
    val headerKicker: String,
    val section: NavSection,
    val iconOutlined: ImageVector,
    val iconFilled: ImageVector,
) {
    RESUMEN(
        route = "resumen",
        label = "Resumen",
        shortLabel = "Resumen",
        headerTitle = "RESUMEN DEL TALLER",
        headerKicker = "CHOCOLATERÍA · GESTIÓN DIARIA",
        section = NavSection.GENERAL,
        iconOutlined = Icons.Outlined.Dashboard,
        iconFilled = Icons.Rounded.Dashboard,
    ),
    MATERIAS_PRIMAS(
        route = "materias_primas",
        label = "Materias primas",
        shortLabel = "Insumos",
        headerTitle = "MATERIAS PRIMAS",
        headerKicker = "ALMACÉN DE INSUMOS · CONTROL DE EXISTENCIAS",
        section = NavSection.INVENTARIO,
        iconOutlined = Icons.Outlined.Inventory2,
        iconFilled = Icons.Rounded.Inventory2,
    ),
    PROVEEDORES_COMPRAS(
        route = "proveedores_compras",
        label = "Proveedores y compras",
        shortLabel = "Compras",
        headerTitle = "PROVEEDORES Y COMPRAS",
        headerKicker = "ABASTECIMIENTO · DIRECTORIO Y ENTRADAS",
        section = NavSection.INVENTARIO,
        iconOutlined = Icons.Outlined.LocalShipping,
        iconFilled = Icons.Rounded.LocalShipping,
    ),
    RECETAS_COSTOS(
        route = "recetas_costos",
        label = "Recetas y costos",
        shortLabel = "Recetas",
        headerTitle = "RECETAS Y COSTOS",
        headerKicker = "OBRADOR · FORMULACIÓN Y ESCANDALLO",
        section = NavSection.OBRADOR,
        iconOutlined = Icons.Outlined.MenuBook,
        iconFilled = Icons.Rounded.MenuBook,
    ),
    PRODUCCION_LOTES(
        route = "produccion_lotes",
        label = "Producción por lotes",
        shortLabel = "Producción",
        headerTitle = "PRODUCCIÓN POR LOTES",
        headerKicker = "OBRADOR · ELABORACIÓN",
        section = NavSection.OBRADOR,
        iconOutlined = Icons.Outlined.Factory,
        iconFilled = Icons.Rounded.Factory,
    ),
    PRODUCTOS_TERMINADOS(
        route = "productos_terminados",
        label = "Productos terminados",
        shortLabel = "Productos",
        headerTitle = "PRODUCTOS TERMINADOS",
        headerKicker = "OBRADOR · INVENTARIO FINAL",
        section = NavSection.OBRADOR,
        iconOutlined = Icons.Outlined.Inventory,
        iconFilled = Icons.Rounded.Inventory,
    ),
    CONSUMOS_GASTOS(
        route = "consumos_gastos",
        label = "Consumos y gastos",
        shortLabel = "Consumos",
        headerTitle = "CONSUMOS Y GASTOS",
        headerKicker = "COMERCIAL Y CAJA · SALIDAS DE INVENTARIO",
        section = NavSection.COMERCIAL,
        iconOutlined = Icons.Outlined.Assignment,
        iconFilled = Icons.Rounded.Assignment,
    ),
    VENTAS_CAJA(
        route = "ventas_caja",
        label = "Ventas y caja",
        shortLabel = "Ventas",
        headerTitle = "VENTAS Y CAJA",
        headerKicker = "COMERCIAL Y CAJA · PUNTO DE VENTA",
        section = NavSection.COMERCIAL,
        iconOutlined = Icons.Outlined.ReceiptLong,
        iconFilled = Icons.Rounded.ReceiptLong,
    ),
    DATOS_AUDITORIA(
        route = "datos_auditoria",
        label = "Datos y auditoría",
        shortLabel = "Sistema",
        headerTitle = "DATOS Y AUDITORÍA",
        headerKicker = "SISTEMA · RESPALDO Y TRAZABILIDAD",
        section = NavSection.SISTEMA,
        iconOutlined = Icons.Outlined.Settings,
        iconFilled = Icons.Rounded.Settings,
    ),
}

enum class DashboardPeriod(val label: String) {
    TODAY("Hoy"),
    WEEK("Últimos 7 días"),
    MONTH("Este mes"),
}
