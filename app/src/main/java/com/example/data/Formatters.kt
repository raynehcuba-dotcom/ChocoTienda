package com.example.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val esLocale = Locale("es", "CU")
    private val usNumberLocale = Locale.US

    fun formatCup(amount: Double, decimals: Int = 2, prefix: String = "CUP "): String {
        val nf = NumberFormat.getNumberInstance(usNumberLocale).apply {
            minimumFractionDigits = decimals.coerceIn(0, 2)
            maximumFractionDigits = decimals.coerceIn(0, 2)
            isGroupingUsed = true
        }
        return if (amount < 0) "-$prefix${nf.format(kotlin.math.abs(amount))}" else "$prefix${nf.format(amount)}"
    }

    fun formatQuantity(qty: Double, unit: String): String {
        val nf = NumberFormat.getNumberInstance(usNumberLocale).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = if (unit == "u" || unit == "unidad") 0 else 2
            isGroupingUsed = true
        }
        return "${nf.format(qty)} $unit"
    }

    fun formatPercent(pct: Double): String = String.format(usNumberLocale, "%.1f%%", pct)

    fun formatFileSize(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 0.1) {
            String.format(usNumberLocale, "%.1f MB", mb)
        } else {
            val kb = (bytes / 1024.0).coerceAtLeast(1.0)
            String.format(usNumberLocale, "%.0f KB", kb)
        }
    }

    fun formatShortDateTime(millis: Long): String =
        SimpleDateFormat("dd/MM HH:mm", esLocale).format(Date(millis))

    fun formatDateOnly(millis: Long): String =
        SimpleDateFormat("dd/MM/yyyy", esLocale).format(Date(millis))

    fun formatBackupStamp(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd · HH:mm", esLocale).format(Date(millis))

    fun formatHeaderDate(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale("es", "ES"))
            .format(Date(millis))
            .uppercase(Locale("es", "ES"))
            .replace(".", "")

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun daysAgoMillis(days: Int, hour: Int = 10, minute: Int = 0): Long =
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -days)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
