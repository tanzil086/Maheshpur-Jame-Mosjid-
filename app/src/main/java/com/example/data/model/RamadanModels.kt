package com.example.data.model

import com.example.util.BanglaUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Single day row of the Ramadan Sehri & Iftar schedule.
 * Times are stored in 24-hour "HH:mm" format so admins can adjust precisely
 * and live countdown calculations stay exact.
 */
data class RamadanDaySchedule(
    val dayNumber: Int,
    val dateLabelBn: String,
    val dayNameBn: String,
    val sehriEnd24h: String,
    val fajrAzan24h: String,
    val iftar24h: String
)

data class RamadanScheduleConfig(
    val titleBn: String,
    val subtitleBn: String,
    val noticeBn: String,
    val activeDay: Int,
    val days: List<RamadanDaySchedule>,
    val updatedAtMillis: Long = 0L
) {
    val currentDaySchedule: RamadanDaySchedule
        get() = days.firstOrNull { it.dayNumber == activeDay } ?: days.first()

    fun toJson(): String {
        val root = JSONObject().apply {
            put("titleBn", titleBn)
            put("subtitleBn", subtitleBn)
            put("noticeBn", noticeBn)
            put("activeDay", activeDay)
            put("updatedAtMillis", updatedAtMillis)
            val arr = JSONArray()
            days.forEach { d ->
                arr.put(
                    JSONObject().apply {
                        put("dayNumber", d.dayNumber)
                        put("dateLabelBn", d.dateLabelBn)
                        put("dayNameBn", d.dayNameBn)
                        put("sehriEnd24h", d.sehriEnd24h)
                        put("fajrAzan24h", d.fajrAzan24h)
                        put("iftar24h", d.iftar24h)
                    }
                )
            }
            put("days", arr)
        }
        return root.toString()
    }

    companion object {
        fun fromJsonOrDefault(raw: String?): RamadanScheduleConfig {
            if (raw.isNullOrBlank()) return defaultRamadanSchedule()
            return try {
                val obj = JSONObject(raw)
                val arr = obj.optJSONArray("days") ?: return defaultRamadanSchedule()
                val parsedDays = buildList {
                    for (i in 0 until arr.length()) {
                        val d = arr.optJSONObject(i) ?: continue
                        val num = d.optInt("dayNumber", i + 1).coerceIn(1, 30)
                        add(
                            RamadanDaySchedule(
                                dayNumber = num,
                                dateLabelBn = d.optString("dateLabelBn", "দিন ${BanglaUtils.toBanglaDigits(num)}"),
                                dayNameBn = d.optString("dayNameBn", ""),
                                sehriEnd24h = normalizeHhMm(d.optString("sehriEnd24h", "05:00"), "05:00"),
                                fajrAzan24h = normalizeHhMm(d.optString("fajrAzan24h", "05:06"), "05:06"),
                                iftar24h = normalizeHhMm(d.optString("iftar24h", "18:05"), "18:05")
                            )
                        )
                    }
                }
                if (parsedDays.isEmpty()) {
                    defaultRamadanSchedule()
                } else {
                    RamadanScheduleConfig(
                        titleBn = obj.optString("titleBn", "পবিত্র মাহে রমজান"),
                        subtitleBn = obj.optString("subtitleBn", "মহেশপুর, কালাই, জয়পুরহাট অঞ্চলের সময়সূচি"),
                        noticeBn = obj.optString("noticeBn", DEFAULT_RAMADAN_NOTICE),
                        activeDay = obj.optInt("activeDay", 1).coerceIn(1, 30),
                        days = parsedDays.sortedBy { it.dayNumber },
                        updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                    )
                }
            } catch (_: Exception) {
                defaultRamadanSchedule()
            }
        }
    }
}

const val DEFAULT_RAMADAN_NOTICE =
    "এটি আনুমানিক সময়সূচি। মসজিদ কমিটি অ্যাডমিন প্যানেল থেকে ইসলামিক ফাউন্ডেশনের চূড়ান্ত ক্যালেন্ডার অনুযায়ী তারিখ ও সময় আপডেট করতে পারবেন।"

fun normalizeHhMm(raw: String, fallback: String): String {
    val eng = raw.trim()
        .replace('০', '0').replace('১', '1').replace('২', '2').replace('৩', '3').replace('৪', '4')
        .replace('৫', '5').replace('৬', '6').replace('৭', '7').replace('৮', '8').replace('৯', '9')
    val parts = eng.split(":")
    if (parts.size != 2) return fallback
    val h = parts[0].trim().toIntOrNull() ?: return fallback
    val m = parts[1].trim().toIntOrNull() ?: return fallback
    if (h !in 0..23 || m !in 0..59) return fallback
    return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
}

fun shiftHhMm(hhMm: String, deltaMinutes: Int): String {
    val norm = normalizeHhMm(hhMm, "05:00")
    val parts = norm.split(":")
    val total = (parts[0].toInt() * 60 + parts[1].toInt() + deltaMinutes).mod(24 * 60)
    val h = total / 60
    val m = total % 60
    return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
}

/**
 * Default 30-day Ramadan schedule template approximating Joypurhat/Kalai (North Bengal) progression.
 * Admins can edit every single day or bulk-shift all 30 days by +/- 1 minute from the Admin panel.
 */
fun defaultRamadanSchedule(): RamadanScheduleConfig {
    val startSehriMin = 5 * 60 + 14  // 05:14
    val startIftarMin = 18 * 60 + 0  // 18:00
    val weekdays = listOf("বৃহঃ", "শুক্র", "শনি", "রবি", "সোম", "মঙ্গল", "বুধ")
    val days = (1..30).map { day ->
        val idx = day - 1
        // Gradual seasonal shift: Sehri gets earlier (~1.1 min/day), Iftar gets later (~0.5 min/day)
        val sehriTotal = startSehriMin - (idx * 35 / 30)
        val fajrTotal = sehriTotal + 6
        val iftarTotal = startIftarMin + (idx * 16 / 30)
        val fmt = { total: Int ->
            "${(total / 60).toString().padStart(2, '0')}:${(total % 60).toString().padStart(2, '0')}"
        }
        RamadanDaySchedule(
            dayNumber = day,
            dateLabelBn = "রমজান ${BanglaUtils.toBanglaDigits(day.toString().padStart(2, '0'))}",
            dayNameBn = weekdays[idx % weekdays.size],
            sehriEnd24h = fmt(sehriTotal),
            fajrAzan24h = fmt(fajrTotal),
            iftar24h = fmt(iftarTotal)
        )
    }
    return RamadanScheduleConfig(
        titleBn = "পবিত্র মাহে রমজান",
        subtitleBn = "মহেশপুর, মোলামগাড়ীহাট, কালাই, জয়পুরহাট",
        noticeBn = DEFAULT_RAMADAN_NOTICE,
        activeDay = 1,
        days = days,
        updatedAtMillis = 0L
    )
}

data class RamadanCountdownInfo(
    val nextLabelBn: String,
    val nextTimeBn: String,
    val isIftarNext: Boolean,
    val remainingSeconds: Long
)

fun computeRamadanCountdown(day: RamadanDaySchedule, nowMillis: Long): RamadanCountdownInfo {
    val cal = BanglaUtils.currentCalendarBD(nowMillis)
    val nowSec = cal.get(Calendar.HOUR_OF_DAY) * 3600L +
        cal.get(Calendar.MINUTE) * 60L +
        cal.get(Calendar.SECOND)

    fun toSec(hhMm: String, fallback: Long): Long {
        val norm = normalizeHhMm(hhMm, "")
        if (norm.isBlank()) return fallback
        val parts = norm.split(":")
        return parts[0].toLong() * 3600L + parts[1].toLong() * 60L
    }

    val sehriSec = toSec(day.sehriEnd24h, 5 * 3600L)
    val iftarSec = toSec(day.iftar24h, 18 * 3600L)

    return when {
        nowSec < sehriSec -> RamadanCountdownInfo(
            nextLabelBn = "সেহরির শেষ সময়",
            nextTimeBn = BanglaUtils.formatTime24hToBn(day.sehriEnd24h),
            isIftarNext = false,
            remainingSeconds = (sehriSec - nowSec).coerceAtLeast(0L)
        )
        nowSec < iftarSec -> RamadanCountdownInfo(
            nextLabelBn = "ইফতারের সময়",
            nextTimeBn = BanglaUtils.formatTime24hToBn(day.iftar24h),
            isIftarNext = true,
            remainingSeconds = (iftarSec - nowSec).coerceAtLeast(0L)
        )
        else -> {
            val remainingToNextSehri = (24 * 3600L - nowSec) + sehriSec
            RamadanCountdownInfo(
                nextLabelBn = "আগামী সেহরির শেষ সময়",
                nextTimeBn = BanglaUtils.formatTime24hToBn(day.sehriEnd24h),
                isIftarNext = false,
                remainingSeconds = remainingToNextSehri.coerceAtLeast(0L)
            )
        }
    }
}
