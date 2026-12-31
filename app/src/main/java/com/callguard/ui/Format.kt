package com.callguard.ui

import com.callguard.core.PhoneNumber
import com.callguard.core.PhoneNumbers
import com.callguard.data.CallLogEntry
import com.callguard.identity.Confidence
import com.callguard.identity.SourceKind
import java.text.BreakIterator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Calls since local midnight. A call is identified when it carried a name. */
data class TodayStats(
    val total: Int,
    val identified: Int,
    val silenced: Int,
    val blocked: Int,
)

fun todayStats(calls: List<CallLogEntry>): TodayStats {
    val midnight =
        LocalDate
            .now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    val today = calls.filter { it.timestamp >= midnight }
    return TodayStats(
        total = today.size,
        identified = today.count { it.name != null },
        silenced = today.count { it.outcome == "SILENCED" },
        blocked = today.count { it.outcome == "BLOCKED" },
    )
}

/** "+91 98765 01234" for Indian numbers, E.164 otherwise. */
fun displayNumber(e164: String): String = PhoneNumbers.format(PhoneNumber(e164))

/** The number without its +91 country code, which is how it is typed on the keypad. */
fun nationalDigits(e164: String): String = e164.removePrefix("+91")

/** Up to two initials; "??" when there is no name. */
fun initialsOf(name: String?): String {
    val words = name.orEmpty().split(' ').filter { it.isNotBlank() }
    return if (words.isEmpty()) "??" else words.take(2).joinToString("") { firstCharacter(it) }
}

/** The first user-perceived character, so an emoji, flag or skin-toned emoji is never split. */
private fun firstCharacter(word: String): String {
    val breaks = BreakIterator.getCharacterInstance()
    breaks.setText(word)
    return word.substring(0, breaks.next())
}

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

fun timeLabel(millis: Long): String = TIME.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

private val DATE_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val WEEKDAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

/** Conversation-list time: the clock time today, Yesterday, a weekday within the last week, else the date. */
fun listTimeLabel(
    millis: Long,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val at = Instant.ofEpochMilli(millis).atZone(zone)
    val days = ChronoUnit.DAYS.between(at.toLocalDate(), Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
    return when (days) {
        0L -> TIME.format(at)
        1L -> "Yesterday"
        in 2L..6L -> WEEKDAY.format(at)
        else -> DATE_SHORT.format(at)
    }
}

/** Today, Yesterday, or the calendar date. */
fun dayLabel(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> DATE.format(date)
    }
}

/** Short source name in capitals, for the caller card and the incoming call notification. Screens use [screenLabel]. */
fun SourceKind.label(): String =
    when (this) {
        SourceKind.CNAP -> "CNAP"
        SourceKind.LOCAL_CONTACT -> "CONTACT"
        SourceKind.GOOGLE_CONTACTS -> "GOOGLE"
        SourceKind.OPERATOR_SERVICE -> "OPERATOR"
        SourceKind.APP_PROFILE -> "APP"
        SourceKind.ON_DEVICE_CACHE -> "CACHE"
        SourceKind.BUNDLED_DATABASE -> "BUNDLED"
        SourceKind.ONLINE_LOOKUP -> "ONLINE"
        SourceKind.NONE -> "NO MATCH"
    }

/** Short source name for tags on the app's own screens. */
fun SourceKind.screenLabel(): String =
    when (this) {
        SourceKind.CNAP -> "CNAP"
        SourceKind.LOCAL_CONTACT -> "Contact"
        SourceKind.GOOGLE_CONTACTS -> "Google"
        SourceKind.OPERATOR_SERVICE -> "Operator"
        SourceKind.APP_PROFILE -> "App"
        SourceKind.ON_DEVICE_CACHE -> "Cache"
        SourceKind.BUNDLED_DATABASE -> "Bundled"
        SourceKind.ONLINE_LOOKUP -> "Online"
        SourceKind.NONE -> "No match"
    }

/** How sure a name is, for tags on the app's own screens. */
fun Confidence.screenLabel(): String =
    when (this) {
        Confidence.HIGH -> "High"
        Confidence.MEDIUM -> "Medium"
        Confidence.LOW -> "Low"
        Confidence.NONE -> "None"
    }
