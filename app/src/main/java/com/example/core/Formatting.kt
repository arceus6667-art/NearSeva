package com.example.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object MoneyFormatter {
    private val indianLocale = Locale("en", "IN")

    fun formatPaise(paise: Int): String {
        val rupees = paise / 100.0
        val formatter = NumberFormat.getCurrencyInstance(indianLocale).apply {
            maximumFractionDigits = if (paise % 100 == 0) 0 else 2
            minimumFractionDigits = 0
        }
        return formatter.format(rupees)
    }
}

data class IstBookingSlot(
    val displayLabelIst: String,
    val startUtcIso: String,
    val endUtcIso: String,
)

object DateTimeUtil {
    val UTC_ZONE: TimeZone = TimeZone.getTimeZone("UTC")
    val IST_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private fun utcIsoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = UTC_ZONE
        }

    private fun utcIsoMillisFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = UTC_ZONE
        }

    private fun istDisplayFormat(): SimpleDateFormat =
        SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply {
            timeZone = IST_ZONE
        }

    private fun istTimeOnlyFormat(): SimpleDateFormat =
        SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = IST_ZONE
        }

    fun parseUtc(isoString: String): Date? {
        return try {
            utcIsoMillisFormat().parse(isoString)
        } catch (_: Exception) {
            try {
                utcIsoFormat().parse(isoString)
            } catch (_: Exception) {
                try {
                    val normalized = isoString.replace("+00:00", "Z")
                    utcIsoFormat().parse(normalized.substringBefore(".") + if (normalized.endsWith("Z")) "" else "Z")
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    fun formatUtcAsIst(utcIso: String): String {
        val date = parseUtc(utcIso) ?: return utcIso
        return "${istDisplayFormat().format(date)} IST"
    }

    fun formatUtcTimeAsIst(utcIso: String): String {
        val date = parseUtc(utcIso) ?: return utcIso
        return istTimeOnlyFormat().format(date)
    }

    fun toUtcIso(date: Date): String = utcIsoFormat().format(date)

    fun upcomingIstSlots(nowMillis: Long = System.currentTimeMillis()): List<IstBookingSlot> {
        val slots = mutableListOf<IstBookingSlot>()
        val cal = Calendar.getInstance(IST_ZONE).apply {
            timeInMillis = nowMillis
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.HOUR_OF_DAY, 2)
        }
        val dayFmt = SimpleDateFormat("EEE dd MMM", Locale.US).apply { timeZone = IST_ZONE }
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = IST_ZONE }

        repeat(6) { index ->
            val slotCal = (cal.clone() as Calendar).apply {
                if (index >= 3) {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 9 + (index - 3) * 3)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                } else {
                    add(Calendar.HOUR_OF_DAY, index * 2)
                    if (get(Calendar.HOUR_OF_DAY) >= 21 || get(Calendar.HOUR_OF_DAY) < 8) {
                        add(Calendar.DAY_OF_YEAR, 1)
                        set(Calendar.HOUR_OF_DAY, 9 + index * 2)
                    }
                }
            }
            val startDate = slotCal.time
            val endDate = Date(startDate.time + 60 * 60 * 1000L)
            slots.add(
                IstBookingSlot(
                    displayLabelIst = "${dayFmt.format(startDate)} • ${timeFmt.format(startDate)} IST",
                    startUtcIso = toUtcIso(startDate),
                    endUtcIso = toUtcIso(endDate),
                )
            )
        }
        return slots
    }
}
