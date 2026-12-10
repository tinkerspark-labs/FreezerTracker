package app.tinkerspark.freezertracker.sheet

/**
 * Layout constants for the PDF sheet (points). Pure Kotlin, no Android imports.
 *
 * Vertical model inside a column, top to bottom:
 *   banner (bannerHeight) + bannerGap,
 *   then for each item: nameHeight + rows * rowPitch + itemGap,
 *   then categoryGap after the last item of a category.
 */
data class SheetSpec(
    val pageWidth: Float = 420f,
    val pageHeight: Float = 595f,
    val margin: Float = 24f,
    val gutter: Float = 16f,
    val columnWidth: Float = 178f,
    val headerHeight: Float = 44f,
    val contentGap: Float = 8f,
    val bannerHeight: Float = 22f,
    val bannerGap: Float = 4f,
    val nameHeight: Float = 16f,
    val nameBaseline: Float = 12f,
    val bubbleDiameter: Float = 14f,
    val bubbleGap: Float = 3f,
    val rowPitch: Float = 18f,
    val itemGap: Float = 4f,
    val categoryGap: Float = 8f,
    val bubblesPerRow: Int = 10
) {
    /** Top of the area under the header band. */
    val contentTop: Float get() = margin + headerHeight + contentGap

    /** Nothing may be placed below this y. */
    val contentBottom: Float get() = pageHeight - margin
}
