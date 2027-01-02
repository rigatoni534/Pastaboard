package com.rigatoni534.pastaboard.stats

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.roundToLong

/** The kinds of time span the stats screen can show. */
enum class StatsRange(val label: String) { AllTime("All time"), Year("Year"), Month("Month"), Week("Week"), Day("Day") }

/** Totals over a span of days, plus the days themselves (only days with typing). */
data class Totals(val words: Long, val letters: Long, val millis: Long, val days: List<DayStats>) {
    val autocorrected get() = days.sumOf { it.autocorrected }
    val undone get() = days.sumOf { it.undone }
    val fixed get() = days.sumOf { it.fixed }
    val backspaces get() = days.sumOf { it.backspaces }
    /** Typos as a share of words, 0 to 1: what autocorrect had to fix (and got right) plus what you fixed. */
    val typoRate: Double get() = if (typoWords == 0L) 0.0 else ((autocorrected - undone).coerceAtLeast(0) + fixed).toDouble().div(typoWords).coerceAtMost(1.0)
    /** Typos are only counted from v33 on, so days from before that don't count as clean ones. */
    private val typoDays get() = days.dropWhile { it.autocorrected + it.undone + it.fixed + it.backspaces == 0L }
    val typoWords: Long get() = typoDays.sumOf { it.words }
    val typoLetters: Long get() = typoDays.sumOf { it.letters }
    val activeDays get() = days.count { it.words > 0 || it.letters > 0 || it.millis() > 0 }
    val best: DayStats? get() = days.maxByOrNull { it.words }
    /** Words per minute while actually typing (gaps over a few seconds don't count). */
    val wpm: Double get() = if (millis < 30_000) 0.0 else words / (millis / 60_000.0)
    val avgWordLength: Double get() = if (words == 0L) 0.0 else letters.toDouble() / words
    val isEmpty get() = words == 0L && letters == 0L && millis == 0L

    /** Longest run of days in a row with any typing. */
    val longestStreak: Int
        get() {
            var best = 0
            var run = 0
            var prev: LocalDate? = null
            for (d in days.filter { it.words > 0 || it.letters > 0 }.map { it.date }.sorted()) {
                run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
                if (run > best) best = run
                prev = d
            }
            return best
        }

    companion object {
        fun of(history: Map<LocalDate, DayStats>, from: LocalDate, to: LocalDate): Totals {
            val days = history.values.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.sortedBy { it.date }
            return Totals(days.sumOf { it.words }, days.sumOf { it.letters }, days.sumOf { it.typingMillis }, days)
        }
    }
}

private fun DayStats.millis() = typingMillis

val weekFields: WeekFields get() = WeekFields.of(Locale.getDefault())

/** First and last day of the span of [range] that holds [anchor]. */
fun spanOf(range: StatsRange, anchor: LocalDate, history: Map<LocalDate, DayStats>): Pair<LocalDate, LocalDate> = when (range) {
    StatsRange.AllTime -> (history.keys.minOrNull() ?: anchor) to LocalDate.now()
    StatsRange.Year -> anchor.withDayOfYear(1) to anchor.withDayOfYear(anchor.lengthOfYear())
    StatsRange.Month -> anchor.withDayOfMonth(1) to anchor.withDayOfMonth(anchor.lengthOfMonth())
    StatsRange.Week -> {
        val start = anchor.with(weekFields.dayOfWeek(), 1)
        start to start.plusDays(6)
    }
    StatsRange.Day -> anchor to anchor
}

fun step(range: StatsRange, anchor: LocalDate, by: Long): LocalDate = when (range) {
    StatsRange.AllTime -> anchor
    StatsRange.Year -> anchor.plusYears(by)
    StatsRange.Month -> anchor.plusMonths(by)
    StatsRange.Week -> anchor.plusWeeks(by)
    StatsRange.Day -> anchor.plusDays(by)
}

fun spanLabel(range: StatsRange, anchor: LocalDate, history: Map<LocalDate, DayStats>): String {
    val locale = Locale.getDefault()
    val (from, to) = spanOf(range, anchor, history)
    val today = LocalDate.now()
    return when (range) {
        StatsRange.AllTime -> if (history.isEmpty()) "All time" else "Since " + from.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        StatsRange.Year -> anchor.year.toString()
        StatsRange.Month -> YearMonth.from(anchor).format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        StatsRange.Week -> when {
            !today.isBefore(from) && !today.isAfter(to) -> "This week"
            !today.minusWeeks(1).isBefore(from) && !today.minusWeeks(1).isAfter(to) -> "Last week"
            else -> {
                val f = DateTimeFormatter.ofPattern("MMM d", locale)
                "${from.format(f)} – ${to.format(f)}" + if (to.year != today.year) ", ${to.year}" else ""
            }
        }
        StatsRange.Day -> when (anchor) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> anchor.format(DateTimeFormatter.ofPattern(if (anchor.year == today.year) "EEE, MMM d" else "EEE, MMM d, yyyy", locale))
        }
    }
}

/** One bar of a chart: its label and the day range it covers. */
data class Bucket(val label: String, val from: LocalDate, val to: LocalDate)

/** How a span is split into bars: days of a week or month, months of a year, years of all time. */
fun bucketsOf(range: StatsRange, anchor: LocalDate, history: Map<LocalDate, DayStats>): List<Bucket> {
    val locale = Locale.getDefault()
    val (from, to) = spanOf(range, anchor, history)
    return when (range) {
        StatsRange.Day -> emptyList()
        StatsRange.Week -> (0L until 7L).map { i ->
            val d = from.plusDays(i)
            Bucket(d.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), d, d)
        }
        StatsRange.Month -> (0L until from.lengthOfMonth()).map { i ->
            val d = from.plusDays(i)
            Bucket(if (d.dayOfMonth == 1 || d.dayOfMonth % 5 == 0) d.dayOfMonth.toString() else "", d, d)
        }
        StatsRange.Year -> (1..12).map { m ->
            val ym = YearMonth.of(anchor.year, m)
            Bucket(ym.month.getDisplayName(TextStyle.NARROW, locale), ym.atDay(1), ym.atEndOfMonth())
        }
        StatsRange.AllTime -> {
            val firstYear = from.year
            val lastYear = to.year
            if (lastYear > firstYear) {
                (firstYear..lastYear).map { y -> Bucket(y.toString().takeLast(2).let { "'$it" }, LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31)) }
            } else {
                // Just one year so far: show its months instead.
                var ym = YearMonth.from(from)
                val end = YearMonth.from(to)
                buildList {
                    while (!ym.isAfter(end)) {
                        add(Bucket(ym.month.getDisplayName(TextStyle.SHORT, locale).take(3), ym.atDay(1), ym.atEndOfMonth()))
                        ym = ym.plusMonths(1)
                    }
                }
            }
        }
    }
}

// ---- Formatting ----------------------------------------------------------------------------------

fun fmt(n: Long): String = NumberFormat.getIntegerInstance().format(n)

fun fmt1(x: Double): String = if (x >= 10 || x == x.roundToLong().toDouble()) fmt(x.roundToLong()) else "%.1f".format(x)

fun shortNumber(n: Long): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000f)
    n >= 10_000 -> "${n / 1_000}k"
    n >= 1_000 -> "%.1fk".format(n / 1_000f)
    else -> n.toString()
}

fun duration(millis: Long): String {
    val totalMinutes = millis / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 -> "${fmt(hours)}h ${minutes}m"
        totalMinutes > 0 -> "${totalMinutes}m"
        else -> "${millis / 1000}s"
    }
}

fun longDate(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()))

fun weekdayName(d: DayOfWeek): String = d.getDisplayName(TextStyle.FULL, Locale.getDefault())

// ---- Wrapped ---------------------------------------------------------------------------------------

/** Wrapped opens up on Christmas and stays around until the year ends. */
fun wrappedOpen(today: LocalDate = LocalDate.now()): Boolean = !MonthDay.from(today).isBefore(MonthDay.of(12, 25))

/** A comparison for a fun fact: how big something is and how to say it. */
private class Benchmark(val size: Double, val one: String, val many: String)

/**
 * Picks the biggest thing that [value] gets close to or beats, and says how it compares:
 * "almost a 40-hour work week", "2.3 work weeks", and so on.
 */
private fun compare(value: Double, marks: List<Benchmark>): String? {
    val fit = marks.sortedByDescending { it.size }.firstOrNull { value >= it.size * 0.85 } ?: return null
    val ratio = value / fit.size
    return when {
        ratio < 0.97 -> "almost ${fit.one}"
        ratio < 1.1 -> "about ${fit.one}"
        else -> "${fmt1(ratio)}× ${fit.many}"
    }
}

private val TimeMarks = listOf(
    Benchmark(3.5, "a long shower", "long showers"),
    Benchmark(22.0, "an episode of a sitcom", "sitcom episodes"),
    Benchmark(120.0, "a whole movie", "movies back to back"),
    Benchmark(480.0, "a full work day", "full work days"),
    Benchmark(686.0, "the extended Lord of the Rings trilogy", "extended Lord of the Rings marathons"),
    Benchmark(840.0, "a flight from New York to Tokyo", "flights from New York to Tokyo"),
    Benchmark(1440.0, "a whole day, without sleeping", "whole days without sleep"),
    Benchmark(2400.0, "a standard 40-hour work week", "40-hour work weeks"),
    Benchmark(10_080.0, "an entire week, nonstop", "entire weeks nonstop"),
)

private val WordMarks = listOf(
    Benchmark(250.0, "a page of a book", "book pages"),
    Benchmark(1_500.0, "a school essay", "school essays"),
    Benchmark(7_500.0, "a short story", "short stories"),
    Benchmark(47_000.0, "The Great Gatsby", "copies of The Great Gatsby"),
    Benchmark(90_000.0, "a typical novel", "novels"),
    Benchmark(480_000.0, "The Lord of the Rings", "copies of The Lord of the Rings"),
    Benchmark(1_080_000.0, "the whole Harry Potter series", "whole Harry Potter series"),
)

/** A short "that's like..." line for a year's typing time. */
fun timeFact(millis: Long): String {
    val minutes = millis / 60_000.0
    val c = compare(minutes, TimeMarks) ?: return "Short and sweet. Quality over quantity."
    return "That's $c."
}

fun wordFact(words: Long): String {
    val c = compare(words.toDouble(), WordMarks) ?: return "Every word counts."
    return "That's $c worth of words."
}

/** Letters to tweets (280 characters) and to texts (about 30 letters each). */
fun letterFact(letters: Long): String {
    val tweets = letters / 280
    return if (tweets >= 2) "Enough to fill ${fmt(tweets)} tweets to the very last character."
    else "Enough for ${fmt((letters / 30).coerceAtLeast(1))} short texts."
}

/** Typing speed against the average phone typist (about 36 words a minute). */
fun speedFact(wpm: Double): String = when {
    wpm <= 0.0 -> "Not enough typing to time yet."
    wpm >= 60 -> "That's faster than most people type on a real keyboard."
    wpm >= 40 -> "Faster than the average phone typist (about 36)."
    wpm >= 32 -> "Right around the average phone typist (about 36)."
    else -> "Slow and steady. Thoughtful typing."
}

/** Everything Wrapped shows for one year. */
data class WrappedStats(
    val year: Int,
    val totals: Totals,
    val busiestDay: DayStats?,
    val busiestMonth: Pair<YearMonth, Long>?,
    val favoriteWeekday: DayOfWeek?,
    val keyPresses: Long,
) {
    companion object {
        fun of(history: Map<LocalDate, DayStats>, year: Int): WrappedStats {
            val t = Totals.of(history, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))
            val month = t.days.groupBy { YearMonth.from(it.date) }.mapValues { (_, d) -> d.sumOf { it.words } }.maxByOrNull { it.value }?.toPair()
            val weekday = t.days.groupBy { it.date.dayOfWeek }.mapValues { (_, d) -> d.sumOf { it.words } }.maxByOrNull { it.value }?.key
            return WrappedStats(year, t, t.best, month, weekday, t.letters + t.words)
        }
    }
}
