package com.neatroots.shelfscannerapp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun DetectionOverlay(
    items: List<OverlayItem>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val stroke = Stroke(width = 3.dp.toPx())
        val tickStroke = Stroke(width = 4.dp.toPx())

        for (item in items) {
            val color = if (item.isNew) OverlayColors.BoxColorNew else OverlayColors.BoxColorSeen
            val rect = androidx.compose.ui.geometry.Rect(
                left = item.rect.left * size.width,
                top = item.rect.top * size.height,
                right = item.rect.right * size.width,
                bottom = item.rect.bottom * size.height
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(rect.left, rect.top),
                size = rect.size,
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                style = stroke
            )

           
            drawTick(
                box = rect,
                isNew = item.isNew,
                stroke = tickStroke
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTick(
    box: Rect,
    isNew: Boolean,
    stroke: Stroke,
) {
    val r = minOf(box.width, box.height) * 0.12f
    val cx = box.left + r * 1.6f
    val cy = box.top + r * 1.6f

   
    drawCircle(
        color = if (isNew) OverlayColors.BoxColorNew else OverlayColors.BoxColorSeen,
        radius = r * 1.15f,
        center = Offset(cx, cy)
    )

    val path = Path().apply {
        moveTo(cx - r * 0.55f, cy)
        lineTo(cx - r * 0.15f, cy + r * 0.35f)
        lineTo(cx + r * 0.65f, cy - r * 0.45f)
    }
    drawPath(
        path = path,
        color = androidx.compose.ui.graphics.Color.White,
        style = stroke
    )
}

