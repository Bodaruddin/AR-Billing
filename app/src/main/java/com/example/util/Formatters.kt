package com.example.util

import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object Formatters {
    private val indianSymbols = DecimalFormatSymbols(Locale("en", "IN"))

    fun formatCurrency(amount: Double, symbol: String = "₹", showDecimals: Boolean = false): String {
        val absVal = kotlin.math.abs(amount)
        val pattern = if (showDecimals || (absVal % 1.0) > 0.009) "##,##,##0.00" else "##,##,##0"
        val df = DecimalFormat(pattern, indianSymbols)
        val prefix = if (amount < 0) "-$symbol" else symbol
        return "$prefix${df.format(absVal)}"
    }

    fun formatCompactCurrency(amount: Double, symbol: String = "₹"): String {
        return when {
            amount >= 10_000_000 -> String.format(Locale.US, "%s%.1fCr", symbol, amount / 10_000_000.0)
            amount >= 100_000 -> String.format(Locale.US, "%s%.1fL", symbol, amount / 100_000.0)
            amount >= 1_000 -> String.format(Locale.US, "%s%.0fk", symbol, amount / 1_000.0)
            else -> formatCurrency(amount, symbol)
        }
    }

    fun formatDate(epochMs: Long): String {
        return SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(epochMs))
    }

    fun formatShortDate(epochMs: Long): String {
        return SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(epochMs))
    }

    fun formatDateTime(epochMs: Long): String {
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(epochMs))
    }

    fun formatTimeOnly(epochMs: Long): String {
        return SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(epochMs))
    }

    fun startOfTodayEpochMs(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfYesterdayEpochMs(): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfMonthEpochMs(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfLastMonthEpochMs(): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfYearEpochMs(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.MONTH, Calendar.JANUARY)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun amountInWords(amount: Double): String {
        val whole = amount.roundToLong().coerceAtLeast(0L)
        if (whole == 0L) return "Zero Rupees Only"
        return "${convertIndianNumber(whole)} Rupees Only"
    }

    private val units = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )
    private val tens = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    private fun twoDigits(n: Int): String {
        return when {
            n == 0 -> ""
            n < 20 -> units[n]
            else -> tens[n / 10] + if (n % 10 != 0) " ${units[n % 10]}" else ""
        }
    }

    private fun convertIndianNumber(n: Long): String {
        if (n == 0L) return ""
        val sb = StringBuilder()
        val crores = (n / 10_000_000L).toInt()
        val lakhs = ((n / 100_000L) % 100L).toInt()
        val thousands = ((n / 1_000L) % 100L).toInt()
        val hundreds = ((n / 100L) % 10L).toInt()
        val rem = (n % 100L).toInt()

        if (crores > 0) sb.append(convertIndianNumber(crores.toLong())).append(" Crore ")
        if (lakhs > 0) sb.append(twoDigits(lakhs)).append(" Lakh ")
        if (thousands > 0) sb.append(twoDigits(thousands)).append(" Thousand ")
        if (hundreds > 0) sb.append(units[hundreds]).append(" Hundred ")
        if (rem > 0) {
            if (sb.isNotEmpty()) sb.append("and ")
            sb.append(twoDigits(rem))
        }
        return sb.toString().trim()
    }
}
