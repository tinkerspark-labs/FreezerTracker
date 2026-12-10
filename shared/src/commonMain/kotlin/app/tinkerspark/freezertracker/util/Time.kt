package app.tinkerspark.freezertracker.util

import kotlin.time.Clock

/** Now, as milliseconds since 1970. Works the same on Android and iOS. */
fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()

/**
 * Today's date in the phone's own time zone, as the start of that day in UTC (see [app.tinkerspark.freezertracker.data.FrozenDates]
 * for why dates are kept that way).
 */
fun todayDayStart(): Long {
    val now = currentTimeMillis()
    return app.tinkerspark.freezertracker.data.FrozenDates.dayStart(now, timeZoneOffsetMillis(now))
}
