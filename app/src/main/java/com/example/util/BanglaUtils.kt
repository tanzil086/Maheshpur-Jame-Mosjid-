package com.example.util

import java.text.DecimalFormat
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.floor

object BanglaUtils {
    val BD_TIMEZONE: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    private val BANGLA_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val ENGLISH_MONTHS_BN = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    private val WEEKDAYS_BN = arrayOf(
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    )

    private val BANGLA_MONTHS = arrayOf(
        "বৈশাখ", "জ্যৈষ্ঠ", "আষাঢ়", "শ্রাবণ", "ভাদ্র", "আশ্বিন",
        "কার্তিক", "অগ্রহায়ণ", "পৌষ", "মাঘ", "ফাল্গুন", "চৈত্র"
    )

    private val HIJRI_MONTHS_BN = arrayOf(
        "মুহররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি",
        "জমাদিউল আউয়াল", "জমাদিউস সানি", "রজব", "শাবান",
        "রমজান", "শাওয়াল", "জিলকদ", "জিলহজ"
    )

    fun toBanglaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') sb.append(BANGLA_DIGITS[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun toBanglaDigits(number: Number): String = toBanglaDigits(number.toString())

    fun normalizePhone(raw: String): String {
        val digits = StringBuilder()
        for (ch in raw) {
            when {
                ch in '0'..'9' -> digits.append(ch)
                ch in '০'..'৯' -> digits.append((ch - '০').toString())
                ch == '+' && digits.isEmpty() -> digits.append(ch)
            }
        }
        return digits.toString()
    }

    fun formatTaka(amount: Double): String {
        val df = DecimalFormat("#,##,##0.##")
        val formatted = df.format(amount)
        return "৳ ${toBanglaDigits(formatted)}"
    }

    fun formatTakaPlain(amount: Double): String {
        val df = DecimalFormat("#,##0")
        return "৳ ${toBanglaDigits(df.format(amount))}"
    }

    fun currentCalendarBD(epochMillis: Long = System.currentTimeMillis()): Calendar {
        return Calendar.getInstance(BD_TIMEZONE).apply { timeInMillis = epochMillis }
    }

    fun formatTime12hBn(hour24: Int, minute: Int, second: Int? = null): String {
        val period = when {
            hour24 in 0..3 -> "রাত"
            hour24 in 4..5 -> "ভোর"
            hour24 in 6..11 -> "সকাল"
            hour24 in 12..15 -> "দুপুর"
            hour24 in 16..17 -> "বিকাল"
            hour24 in 18..19 -> "সন্ধ্যা"
            else -> "রাত"
        }
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val hStr = hour12.toString().padStart(2, '0')
        val mStr = minute.toString().padStart(2, '0')
        val timeCore = if (second != null) {
            val sStr = second.toString().padStart(2, '0')
            "$hStr:$mStr:$sStr"
        } else {
            "$hStr:$mStr"
        }
        return "$period ${toBanglaDigits(timeCore)}"
    }

    fun formatTime24hToBn(hhMm: String): String {
        val parts = hhMm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 5
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val hour12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        val suffix = if (h < 12) "AM" else "PM"
        return "${toBanglaDigits(hour12.toString())}:${toBanglaDigits(m.toString().padStart(2, '0'))} $suffix"
    }

    fun formatEnglishDateBn(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = currentCalendarBD(epochMillis)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = ENGLISH_MONTHS_BN[cal.get(Calendar.MONTH)]
        val year = cal.get(Calendar.YEAR)
        val weekday = WEEKDAYS_BN[cal.get(Calendar.DAY_OF_WEEK) - 1]
        return "$weekday, ${toBanglaDigits(day)} $month ${toBanglaDigits(year)}"
    }

    fun formatShortDateBn(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = currentCalendarBD(epochMillis)
        val day = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val month = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val year = cal.get(Calendar.YEAR)
        return toBanglaDigits("$day/$month/$year")
    }

    fun formatDateTimeStampFile(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = currentCalendarBD(epochMillis)
        val y = cal.get(Calendar.YEAR)
        val m = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val d = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val hh = cal.get(Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
        val mm = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        return "${y}${m}${d}_${hh}${mm}"
    }

    fun formatReceiptDateCode(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = currentCalendarBD(epochMillis)
        val y = cal.get(Calendar.YEAR)
        val m = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val d = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        return "$y$m$d"
    }

    /**
     * Revised Bangladesh Bangla Academy calendar conversion (GMT+6).
     * Pohela Boishakh is always 14 April.
     */
    fun formatBanglaDate(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = currentCalendarBD(epochMillis)
        val gYear = cal.get(Calendar.YEAR)
        val gMonth = cal.get(Calendar.MONTH) + 1 // 1..12
        val gDay = cal.get(Calendar.DAY_OF_MONTH)

        val isLeap = (gYear % 4 == 0 && gYear % 100 != 0) || (gYear % 400 == 0)
        val bYear = if (gMonth < 4 || (gMonth == 4 && gDay < 14)) gYear - 594 else gYear - 593

        // Days elapsed since April 14 of the corresponding Gregorian year
        val startCal = Calendar.getInstance(BD_TIMEZONE).apply {
            clear()
            set(if (gMonth < 4 || (gMonth == 4 && gDay < 14)) gYear - 1 else gYear, Calendar.APRIL, 14, 0, 0, 0)
        }
        val currCal = Calendar.getInstance(BD_TIMEZONE).apply {
            clear()
            set(gYear, gMonth - 1, gDay, 0, 0, 0)
        }
        var daysSincePohela = ((currCal.timeInMillis - startCal.timeInMillis) / 86_400_000L).toInt()
        if (daysSincePohela < 0) daysSincePohela = 0

        // Revised 2019 Bangla Academy month lengths:
        // 6 months x 31, 5 months x 30, Falgun = 29 (30 in leap year of the Gregorian year containing Falgun)
        val falgunLeap = run {
            val falgunGYear = startCal.get(Calendar.YEAR) + 1
            (falgunGYear % 4 == 0 && falgunGYear % 100 != 0) || (falgunGYear % 400 == 0)
        }
        val monthLengths = intArrayOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, if (falgunLeap) 30 else 29, 30)
        var mIdx = 0
        while (mIdx < 11 && daysSincePohela >= monthLengths[mIdx]) {
            daysSincePohela -= monthLengths[mIdx]
            mIdx++
        }
        val bDay = daysSincePohela + 1
        val unused = isLeap
        return "${toBanglaDigits(bDay)} ${BANGLA_MONTHS[mIdx]} ${toBanglaDigits(bYear)} বঙ্গাব্দ"
    }

    /**
     * Civil tabular Islamic (Hijri) calendar conversion with accurate month names in Bengali.
     */
    fun formatHijriDateBn(epochMillis: Long = System.currentTimeMillis()): String {
        val cal = currentCalendarBD(epochMillis)
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val jd = gregorianToJulianDay(year, month, day)
        val l0 = jd - 1948440 + 10632
        val n = floor((l0 - 1) / 10631.0).toInt()
        val l1 = l0 - 10631 * n + 354
        val j = (floor((10985 - l1) / 5316.0).toInt() * floor((50 * l1) / 17719.0).toInt()) +
            (floor(l1 / 5670.0).toInt() * floor((43 * l1) / 15238.0).toInt())
        val l2 = l1 - (floor((30 - j) / 15.0).toInt() * floor((17719 * j) / 50.0).toInt()) -
            (floor(j / 16.0).toInt() * floor((15238 * j) / 43.0).toInt()) + 29
        val hMonth = floor((24 * l2) / 709.0).toInt().coerceIn(1, 12)
        val hDay = (l2 - floor((709 * hMonth) / 24.0).toInt()).coerceIn(1, 30)
        val hYear = 30 * n + j - 30

        return "${toBanglaDigits(hDay)} ${HIJRI_MONTHS_BN[hMonth - 1]} ${toBanglaDigits(hYear)} হিজরি"
    }

    private fun gregorianToJulianDay(year: Int, month: Int, day: Int): Int {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    /**
     * Converts a numeric BDT amount into formal Bengali words ("কথায়") for official receipts.
     */
    fun amountToBanglaWords(amount: Double): String {
        val whole = abs(amount.toLong())
        if (whole == 0L) return "শূন্য টাকা মাত্র"
        return "${numberToBanglaWords(whole)} টাকা মাত্র"
    }

    private val ONES_BN = arrayOf(
        "", "এক", "দুই", "তিন", "চার", "পাঁচ", "ছয়", "সাত", "আট", "নয়",
        "দশ", "এগারো", "বারো", "তেরো", "চৌদ্দ", "পনেরো", "ষোল", "সতেরো", "আঠারো", "উনিশ",
        "বিশ", "একুশ", "বাইশ", "তেইশ", "চব্বিশ", "পঁচিশ", "ছাব্বিশ", "সাতাশ", "আটাশ", "উনত্রিশ",
        "ত্রিশ", "একত্রিশ", "বত্রিশ", "তেত্রিশ", "চৌত্রিশ", "পঁয়ত্রিশ", "ছত্রিশ", "সাঁইত্রিশ", "আটত্রিশ", "উনচল্লিশ",
        "চল্লিশ", "একচল্লিশ", "বিয়াল্লিশ", "তেতাল্লিশ", "চুয়াল্লিশ", "পঁয়তাল্লিশ", "ছেচল্লিশ", "সাতচল্লিশ", "আটচল্লিশ", "উনপঞ্চাশ",
        "পঞ্চাশ", "একান্ন", "বাহান্ন", "তিপ্পান্ন", "চুয়ান্ন", "পঞ্চান্ন", "ছাপ্পান্ন", "সাতান্ন", "আটান্ন", "উনষাট",
        "ষাট", "একষট্টি", "বাষট্টি", "তেষট্টি", "চৌষট্টি", "পঁয়ষট্টি", "ছেষট্টি", "সাতষট্টি", "আটষট্টি", "উনসত্তর",
        "সত্তর", "একাত্তর", "বাহাত্তর", "তিয়াত্তর", "চুয়াত্তর", "পঁচাত্তর", "ছিয়াত্তর", "সাতাত্তর", "আটাত্তর", "উনআশি",
        "আশি", "একাশি", "বিরাশি", "তিরাশি", "চুরাশি", "পঁচাশি", "ছিয়াশি", "সাতাশি", "আটাশি", "উননব্বই",
        "নব্বই", "একানব্বই", "বিরানব্বই", "তিরানব্বই", "চুরানব্বই", "পঁচানব্বই", "ছিয়ানব্বই", "সাতানব্বই", "আটানব্বই", "নিরানব্বই"
    )

    private fun numberToBanglaWords(n: Long): String {
        if (n < 100) return ONES_BN[n.toInt()]
        val parts = mutableListOf<String>()
        var rem = n
        val crore = rem / 10_000_000L
        if (crore > 0) {
            parts.add("${numberToBanglaWords(crore)} কোটি")
            rem %= 10_000_000L
        }
        val lakh = rem / 100_000L
        if (lakh > 0) {
            parts.add("${ONES_BN[lakh.toInt()]} লক্ষ")
            rem %= 100_000L
        }
        val thousand = rem / 1_000L
        if (thousand > 0) {
            parts.add("${ONES_BN[thousand.toInt()]} হাজার")
            rem %= 1_000L
        }
        val hundred = rem / 100L
        if (hundred > 0) {
            parts.add("${ONES_BN[hundred.toInt()]} শত")
            rem %= 100L
        }
        if (rem > 0) {
            parts.add(ONES_BN[rem.toInt()])
        }
        return parts.joinToString(" ")
    }

    fun isSameDay(millisA: Long, millisB: Long): Boolean {
        val a = currentCalendarBD(millisA)
        val b = currentCalendarBD(millisB)
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameWeek(millisA: Long, millisB: Long): Boolean {
        val diff = abs(millisA - millisB)
        return diff <= 7L * 24L * 60L * 60L * 1000L
    }

    fun isSameMonth(millisA: Long, millisB: Long): Boolean {
        val a = currentCalendarBD(millisA)
        val b = currentCalendarBD(millisB)
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.MONTH) == b.get(Calendar.MONTH)
    }

    fun isSameYear(millisA: Long, millisB: Long): Boolean {
        val a = currentCalendarBD(millisA)
        val b = currentCalendarBD(millisB)
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
    }

    fun formatCountdownBn(remainingSeconds: Long): String {
        val safe = remainingSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        val formatted = "${hours.toString().padStart(2, '0')}:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
        return toBanglaDigits(formatted)
    }

    /**
     * Automatically derives a clean Bengali Book Number (বহি নং) from the unique receiptNumber.
     * Every 100 receipts increments the book number (e.g., 0001 -> "০১/০০০১", 0105 -> "০২/০১০৫").
     */
    fun formatReceiptBookNo(receiptNumber: String): String {
        val numericTail = receiptNumber.substringAfterLast('-').filter { it.isDigit() }
        val seq = numericTail.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val book = ((seq - 1) / 100) + 1
        val bookStr = book.toString().padStart(2, '0')
        val seqStr = seq.toString().padStart(4, '0')
        return toBanglaDigits("$bookStr/$seqStr")
    }
}
