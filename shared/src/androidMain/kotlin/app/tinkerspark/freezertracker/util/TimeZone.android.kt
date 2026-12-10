package app.tinkerspark.freezertracker.util

import java.util.TimeZone

actual fun timeZoneOffsetMillis(atMillis: Long): Long = TimeZone.getDefault().getOffset(atMillis).toLong()
