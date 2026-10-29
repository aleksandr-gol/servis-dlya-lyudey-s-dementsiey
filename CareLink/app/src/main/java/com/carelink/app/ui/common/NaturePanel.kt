package com.carelink.app.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Decorative foliage stays behind the content and has no accessibility semantics. */
@Composable
fun NaturePanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                val stem = Color(0xFFBDC89C).copy(alpha = .28f)
                val w = size.width
                val h = size.height
                drawCircle(Color(0xFF7D906A).copy(alpha = .12f), w * .45f, Offset(w, h))
                val branch = Path().apply {
                    moveTo(w * .99f, h * .96f)
                    cubicTo(w * .72f, h * .72f, w * .95f, h * .45f, w * .77f, h * .13f)
                }
                drawPath(branch, stem, style = Stroke(2.dp.toPx()))
                for (i in 0..3) {
                    val x = w * (.89f - i * .023f)
                    val y = h * (.80f - i * .17f)
                    val direction = if (i % 2 == 0) -1f else 1f
                    val leaf = Path().apply {
                        moveTo(x, y)
                        cubicTo(x + w * .16f * direction, y - h * .02f, x + w * .19f * direction, y - h * .18f, x + w * .15f * direction, y - h * .23f)
                        cubicTo(x + w * .01f * direction, y - h * .17f, x - w * .015f * direction, y - h * .08f, x, y)
                    }
                    drawPath(leaf, stem)
                }
            }
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
fun NatureHeading(eyebrow: String, title: String, subtitle: String) {
    NaturePanel {
        Text(eyebrow, style = MaterialTheme.typography.labelLarge, color = Color(0xFFD9E1CA))
        Text(title, modifier = Modifier.fillMaxWidth(.82f), style = MaterialTheme.typography.headlineMedium)
        Text(subtitle, modifier = Modifier.fillMaxWidth(.85f), style = MaterialTheme.typography.bodySmall, color = Color(0xFFE0E6D8))
    }
}
