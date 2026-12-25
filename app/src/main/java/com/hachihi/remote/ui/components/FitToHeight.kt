package com.hachihi.remote.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/** Thu nhỏ nội dung (giữ tỉ lệ) để vừa chiều cao còn lại của màn hình, không cần cuộn. */
@Composable
fun FitToHeight(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val placeable = measurables.first().measure(
            constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity)
        )
        val availH = constraints.maxHeight
        val finiteH = availH != Constraints.Infinity
        val scale = if (finiteH && placeable.height > availH && placeable.height > 0) {
            availH.toFloat() / placeable.height
        } else 1f
        val w = constraints.maxWidth
        val h = if (finiteH) availH else placeable.height
        layout(w, h) {
            val x = (w - placeable.width) / 2
            placeable.placeWithLayer(x, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
        }
    }
}
