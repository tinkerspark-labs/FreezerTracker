package app.tinkerspark.freezertracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

// Three small line icons drawn in code (2dp stroke, 20dp box), so the app needs no icon library.

/** A left arrow for the back control. */
@Composable
fun BackArrowIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val w = 2.dp.toPx()
        val y = size.height / 2
        drawLine(tint, Offset(3.dp.toPx(), y), Offset(17.dp.toPx(), y), w, StrokeCap.Round)
        drawLine(tint, Offset(3.dp.toPx(), y), Offset(9.dp.toPx(), y - 6.dp.toPx()), w, StrokeCap.Round)
        drawLine(tint, Offset(3.dp.toPx(), y), Offset(9.dp.toPx(), y + 6.dp.toPx()), w, StrokeCap.Round)
    }
}

/** A plus sign. */
@Composable
fun PlusIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val w = 2.dp.toPx()
        val c = size.width / 2
        drawLine(tint, Offset(4.dp.toPx(), c), Offset(16.dp.toPx(), c), w, StrokeCap.Round)
        drawLine(tint, Offset(c, 4.dp.toPx()), Offset(c, 16.dp.toPx()), w, StrokeCap.Round)
    }
}

/** A minus sign. */
@Composable
fun MinusIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val c = size.width / 2
        drawLine(tint, Offset(4.dp.toPx(), c), Offset(16.dp.toPx(), c), 2.dp.toPx(), StrokeCap.Round)
    }
}
