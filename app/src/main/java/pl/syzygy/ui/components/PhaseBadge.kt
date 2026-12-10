package pl.syzygy.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Phase color circle with its emoji icon. */
@Composable
fun PhaseBadge(color: Int, icon: String, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    Box(
        modifier
            .size(size)
            .background(Color(color), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(icon, fontSize = (size.value * 0.5f).sp)
    }
}
