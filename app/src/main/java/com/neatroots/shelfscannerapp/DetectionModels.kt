package com.neatroots.shelfscannerapp

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color

data class OverlayItem(
    val id: String,
    val rect: Rect,
    val label: String?,
    val isNew: Boolean,
)

data class MappedDetection(
    val rect: Rect,
    val label: String?,
    val trackingId: Int?,
    val fingerprint64: ULong,
)

data class SeenUpdateResult(
    val overlayItems: List<OverlayItem>,
    val totalUnique: Int,
)

object OverlayColors {
    val BoxColorNew: Color = Color(0xFF00E676)      // green
    val BoxColorSeen: Color = Color(0xFF29B6F6)     // blue
}

