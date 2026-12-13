package app.tinkerspark.freezertracker.sheet

import app.tinkerspark.freezertracker.data.FrozenDates

/*
 * What goes on the sheet beyond the positions in the plan. The Android and iOS renderers both read it from
 * here, so they only differ in how they draw.
 */

/** Grey of the printed date frozen. */
const val DATE_COLOR = 0xFF666666

/** Least space between a dish's name and its date. */
const val DATE_GAP = 10f

/** Size of the number inside a bubble. */
const val BUBBLE_NUMBER_SIZE = 7f

const val TITLE_RULE_WIDTH = 1.5f
const val HEADING_BAR_WIDTH = 3f
const val DASH_ON = 5f
const val DASH_OFF = 3f

val SheetStyle.dateSize: Float get() = nameSize * 0.8f

val SheetStyle.dashedHeadings: Boolean get() = headingLook == HeadingLook.DASHED_RULE

val SheetStyle.headingRuleWidth: Float get() = if (dashedHeadings) 1.2f else 1f

/** The words of a category heading. */
val PlacedBanner.label: String get() = category.displayName + if (continued) " (cont.)" else ""

/** Where a heading's text starts, or its middle when the style centres headings. */
fun SheetStyle.headingTextX(banner: PlacedBanner): Float =
    if (centerHeadings) banner.x + banner.width / 2 else banner.x + if (headingBar) 8f else 3f

/** The date to print beside a dish, or null when dates are off ([datesAsOf] null) or the dish has none. */
fun PlacedItem.dateText(datesAsOf: Long?): String? =
    datesAsOf?.let { today -> item.frozenAt?.let { FrozenDates.dateText(it, today) } }
