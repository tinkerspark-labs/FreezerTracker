package app.tinkerspark.freezertracker.util

/** How far the phone's local time is ahead of UTC at [atMillis] (milliseconds since 1970), in milliseconds. */
expect fun timeZoneOffsetMillis(atMillis: Long): Long
