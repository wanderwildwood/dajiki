package com.wanderwildwood.dajiki.write

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale

/*
 * How the Sheets tab names what is in the folder: a day in words for a sheet named by date, its
 * own name for any other, and the first line of what is in it. Only the naming: no file is
 * renamed and nothing here writes.
 */

/** A sheet named by date, as this app names them: the day, the minute if any, and "(1)" or "(this phone)". */
data class DatedName(val day: LocalDate, val time: LocalTime?, val tail: String)

/** [name] taken apart, or null where it is a name somebody chose. */
fun datedName(name: String): DatedName? {
    val match = DATED.matchEntire(ownName(name)) ?: return null
    val day = dayInName(name) ?: return null
    val minute = match.groupValues[1]
    val time = if (minute.isEmpty()) {
        null
    } else {
        runCatching { LocalTime.of(minute.take(2).toInt(), minute.drop(2).toInt()) }.getOrNull() ?: return null
    }
    return DatedName(day, time, match.groupValues[2])
}

/** The name without the ending that only says it is text. */
fun ownName(name: String): String {
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || name.substring(dot + 1).lowercase(Locale.ROOT) !in TEXT_ENDINGS) return name
    return name.substring(0, dot)
}

/** Whether [day] is near enough to [today] to be called by its weekday alone. */
fun isThisWeek(day: LocalDate, today: LocalDate): Boolean = ChronoUnit.DAYS.between(day, today) in 1L..6L

/** Today's page among [sheets], chosen as opening it chooses: the Diary folder's first. */
fun todayPage(sheets: List<Sheet>, today: LocalDate, format: Format): Sheet? {
    fun among(some: List<Sheet>): Sheet? =
        pageFor(some.map { it.name }, today, format)?.let { name -> some.firstOrNull { it.name == name } }
    return among(sheets.filter { it.diary }) ?: among(sheets.filterNot { it.diary })
}

/** The first line of a sheet as last read; [line] is null where it could not be read. */
data class Preview(val name: String, val modified: Long, val line: String?)

/** Whether [this] still stands for [sheet]. An undated or unreadable sheet is read again. */
fun Preview.stillGood(sheet: Sheet): Boolean =
    line != null && modified > 0L && modified == sheet.modified && name == sheet.name

/**
 * The first line with anything on it, from the [start] of a sheet. [cut] says there is more
 * of the file than this, so a letter split at the end is not a fault. Empty for an empty
 * sheet; null where the bytes are not UTF-8.
 */
fun firstLine(start: ByteArray, cut: Boolean): String? {
    val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    val out = CharBuffer.allocate(start.size)
    if (decoder.decode(ByteBuffer.wrap(start), out, !cut).isError) return null
    out.flip()
    val line = out.toString().removePrefix("\uFEFF").lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
    // Nothing but blank lines so far, with more to come, is not an empty sheet.
    return line ?: if (cut) "\u2026" else ""
}

/** How much of each sheet is read for its first line. */
const val PREVIEW_BYTES = 400

private val TEXT_ENDINGS = setOf("txt", "md", "markdown", "text")
private val DATED = Regex("""^\d{4}-\d{2}-\d{2}(?: (\d{4}))?((?: \((?:\d+|this phone)\))*)$""")
