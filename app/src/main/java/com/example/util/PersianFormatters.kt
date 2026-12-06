package com.example.util

import com.example.data.Buyer
import com.example.data.Property
import com.example.data.PropertyType
import com.example.data.TransactionType
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale

object PersianFormatters {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    val shamsiMonths = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') sb.append(persianDigits[ch - '0'])
            else sb.append(ch)
        }
        return sb.toString()
    }

    fun formatNumber(value: Long): String {
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = '٬'
        }
        val formatted = DecimalFormat("#,###", symbols).format(value)
        return toPersianDigits(formatted)
    }

    fun formatInt(value: Int): String = toPersianDigits(value.toString())

    fun formatPriceToman(amount: Long?): String {
        if (amount == null || amount <= 0L) return "توافقی"
        return "${formatNumber(amount)} تومان"
    }

    fun formatShortCurrency(amount: Long?): String {
        if (amount == null || amount <= 0L) return "توافقی"
        return when {
            amount >= 1_000_000_000L -> {
                val billions = amount.toDouble() / 1_000_000_000.0
                val text = if (billions % 1.0 == 0.0) {
                    billions.toLong().toString()
                } else {
                    String.format(Locale.US, "%.1f", billions)
                }
                "${toPersianDigits(text)} میلیارد تومان"
            }
            amount >= 1_000_000L -> {
                val millions = amount / 1_000_000L
                "${formatNumber(millions)} میلیون تومان"
            }
            else -> "${formatNumber(amount)} تومان"
        }
    }

    fun formatShortPriceCompact(amount: Long): String {
        return when {
            amount >= 1_000_000_000L -> {
                val billions = amount.toDouble() / 1_000_000_000.0
                val text = if (billions % 1.0 == 0.0) billions.toLong().toString()
                else String.format(Locale.US, "%.1f", billions)
                "${toPersianDigits(text)} میلیارد"
            }
            amount >= 1_000_000L -> "${formatNumber(amount / 1_000_000L)} میلیون"
            else -> formatNumber(amount)
        }
    }

    private fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return Triple(jy, jm, jd)
    }

    private fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jyAdj = jy + 1595
        var days = -355668 + (365 * jyAdj) + ((jyAdj / 33) * 8) + (((jyAdj % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days--
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(
            0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || gy % 400 == 0) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun formatShamsiDate(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val (year, month, day) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        return toPersianDigits(
            String.format(Locale.US, "%04d/%02d/%02d", year, month, day)
        )
    }

    fun formatShamsiDateTime(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val (year, month, day) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return toPersianDigits(
            String.format(Locale.US, "%04d/%02d/%02d - %02d:%02d", year, month, day, hour, minute)
        )
    }

    fun formatTimeOnly(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return toPersianDigits(
            String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        )
    }

    fun currentShamsiParts(): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance()
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun shamsiToEpochMillis(shamsiDate: String, timeStr: String): Long? {
        return runCatching {
            val dateParts = shamsiDate.split("/").map { it.trim().toInt() }
            val timeParts = timeStr.split(":").map { it.trim().toInt() }
            if (dateParts.size < 3 || timeParts.size < 2) return null
            val (gy, gm, gd) = jalaliToGregorian(dateParts[0], dateParts[1], dateParts[2])
            Calendar.getInstance().apply {
                set(Calendar.YEAR, gy)
                set(Calendar.MONTH, gm - 1)
                set(Calendar.DAY_OF_MONTH, gd)
                set(Calendar.HOUR_OF_DAY, timeParts[0])
                set(Calendar.MINUTE, timeParts[1])
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }.getOrNull()
    }

    fun buildDivarSearchUrl(buyer: Buyer): String {
        val city = "dezful"
        val hasVilla = buyer.preferredType.contains(PropertyType.VILLA)
        val hasApartment = buyer.preferredType.contains(PropertyType.APARTMENT)
        val hasLand = buyer.preferredType.contains(PropertyType.LAND)
        val hasShop = buyer.preferredType.contains(PropertyType.SHOP)

        val categorySlug = if (buyer.transactionType == TransactionType.SALE) {
            when {
                hasVilla -> "buy-villa"
                hasApartment -> "buy-apartment"
                hasLand -> "buy-plot-land"
                hasShop -> "buy-commercial-property"
                else -> "buy-residential"
            }
        } else {
            when {
                hasVilla -> "rent-villa"
                hasApartment -> "rent-apartment"
                hasShop -> "rent-commercial-property"
                else -> "rent-residential"
            }
        }

        val params = mutableListOf<String>()
        if (buyer.transactionType == TransactionType.SALE && buyer.budget > 0L) {
            val minPrice = (buyer.budget * 0.9).toLong()
            val maxPrice = (buyer.budget * 1.1).toLong()
            params.add("price=$minPrice-$maxPrice")
        } else if (buyer.transactionType == TransactionType.RENT) {
            buyer.maxDeposit?.takeIf { it > 0L }?.let { dep ->
                params.add("credit=${(dep * 0.9).toLong()}-${(dep * 1.1).toLong()}")
            }
            buyer.maxRent?.takeIf { it > 0L }?.let { rent ->
                params.add("rent=${(rent * 0.9).toLong()}-${(rent * 1.1).toLong()}")
            }
        }

        val queryString = if (params.isNotEmpty()) "?${params.joinToString("&")}" else ""
        return "https://divar.ir/s/$city/$categorySlug$queryString"
    }

    fun buildPropertyShareText(property: Property, consultantName: String): String {
        val featuresList = listOfNotNull(
            if (property.elevator) "آسانسور" else null,
            if (property.parking) "پارکینگ" else null,
            if (property.storage) "انباری" else null
        ).joinToString("، ")

        val priceText = if (property.transactionType == TransactionType.SALE) {
            "قیمت: ${formatPriceToman(property.price)}"
        } else {
            "رهن: ${formatPriceToman(property.deposit)}\nاجاره: ${formatPriceToman(property.rent)}"
        }

        return buildString {
            appendLine("✨ ${property.title} ✨")
            appendLine()
            appendLine("نوع معامله: ${property.transactionType.labelFa}")
            appendLine(priceText)
            appendLine()
            appendLine("نوع ملک: ${property.type.labelFa}")
            appendLine("متراژ: ${property.area?.toInt()?.let { formatInt(it) } ?: "-"} متر")
            appendLine("سال ساخت: ${property.yearBuilt?.let { toPersianDigits(it.toString()) } ?: "-"}")
            appendLine("تعداد اتاق: ${property.rooms?.let { formatInt(it) } ?: "-"}")
            appendLine("آدرس: ${property.address?.ifBlank { "دزفول" } ?: "دزفول"}")
            if (featuresList.isNotBlank()) {
                appendLine()
                appendLine("امکانات: $featuresList")
            }
            appendLine()
            appendLine("توضیحات:")
            appendLine(property.description.ifBlank { "توضیحات ثبت نشده است." })
            appendLine()
            appendLine("---")
            append("⚜️ مشاور املاک: $consultantName ⚜️")
        }
    }
}
