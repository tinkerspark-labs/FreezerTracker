package app.tinkerspark.freezertracker.data

private const val DAY_MILLIS = 86_400_000L
private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/**
 * Date frozen, as plain dates. A date is kept as the start of that day in UTC (milliseconds since 1970), whatever
 * the phone's time zone is, so the same date never shifts a day when the phone changes zone. "Today" is the phone's
 * local date, turned into that form with [dayStart]. Pure Kotlin, no platform imports.
 */
object FrozenDates {
    /** The local date at [millis] (given the zone's [offsetMillis] from UTC) as the start of that day in UTC. */
    fun dayStart(millis: Long, offsetMillis: Long): Long = (millis + offsetMillis).floorDiv(DAY_MILLIS) * DAY_MILLIS

    /** Whole days from [frozenAt] to [today] (both day starts). Never negative. */
    fun ageDays(frozenAt: Long, today: Long): Long = ((today - frozenAt) / DAY_MILLIS).coerceAtLeast(0)

    /** "3 Nov", or "3 Nov 2025" when the year is not [today]'s year. */
    fun dateText(frozenAt: Long, today: Long): String {
        val (year, month, day) = civil(frozenAt.floorDiv(DAY_MILLIS))
        val thisYear = civil(today.floorDiv(DAY_MILLIS)).first
        return if (year == thisYear) "$day ${MONTHS[month - 1]}" else "$day ${MONTHS[month - 1]} $year"
    }

    /** "today", "1 day", "5 days", "3 wks", "6 mths", "2 yrs". */
    fun ageText(days: Long): String = when {
        days < 1 -> "today"
        days == 1L -> "1 day"
        days < 14 -> "$days days"
        days < 60 -> "${days / 7} wks"
        days < 730 -> "${days / 30} mths"
        else -> "${days / 365} yrs"
    }

    /** The line shown under a dish: "Frozen 3 Nov · 5 wks". A date in the future shows no age. */
    fun label(frozenAt: Long, today: Long): String {
        val date = "Frozen ${dateText(frozenAt, today)}"
        return if (frozenAt > today) date else "$date · ${ageText(ageDays(frozenAt, today))}"
    }

    /** True when the dish has been frozen for at least [oldAfterDays] days. A null limit (switched off) is never old. */
    fun isOld(frozenAt: Long?, today: Long, oldAfterDays: Int?): Boolean =
        frozenAt != null && oldAfterDays != null && ageDays(frozenAt, today) >= oldAfterDays

    /** Year, month (1 to 12) and day for a count of days since 1 Jan 1970 (Howard Hinnant's civil-from-days). */
    internal fun civil(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468
        val era = z.floorDiv(146097)
        val dayOfEra = z - era * 146097
        val yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36524 - dayOfEra / 146096) / 365
        val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        val mp = (5 * dayOfYear + 2) / 153
        val day = (dayOfYear - (153 * mp + 2) / 5 + 1).toInt()
        val month = (if (mp < 10) mp + 3 else mp - 9).toInt()
        val year = (yearOfEra + era * 400 + if (month <= 2) 1 else 0).toInt()
        return Triple(year, month, day)
    }
}

/** How the dishes are ordered inside each category. Saved under [saved]. */
enum class ItemSort(val saved: String, val label: String) {
    NAME("name", "Name"),
    OLDEST("oldest", "Oldest first"),
    NEWEST("newest", "Newest first");

    companion object {
        fun fromSaved(saved: String?): ItemSort = entries.firstOrNull { it.saved == saved } ?: NAME
    }
}

/** After how long a dish is marked "old" on the list. Six months unless changed. */
enum class OldLimit(val saved: String, val label: String, val days: Int?) {
    NEVER("off", "Never", null),
    MONTHS_3("3", "3 months", 90),
    MONTHS_6("6", "6 months", 180),
    MONTHS_9("9", "9 months", 270),
    YEAR_1("12", "1 year", 365);

    companion object {
        fun fromSaved(saved: String?): OldLimit = entries.firstOrNull { it.saved == saved } ?: MONTHS_6
    }
}
