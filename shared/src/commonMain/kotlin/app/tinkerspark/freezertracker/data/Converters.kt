package app.tinkerspark.freezertracker.data

import androidx.room.TypeConverter

/**
 * Room TypeConverters for types that are not natively supported.
 * Currently provides conversion for the [Category] enum.
 */
object Converters {
    @TypeConverter
    fun fromCategory(value: Category): String = value.name

    @TypeConverter
    fun toCategory(value: String): Category = Category.valueOf(value)
}
