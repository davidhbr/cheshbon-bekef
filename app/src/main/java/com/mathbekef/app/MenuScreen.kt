package com.mathbekef.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class TileStyle(val c1: Color, val c2: Color, val sample: String, val difficulty: Int)

private val levelStyles = mapOf(
    Level.VERY_EASY to TileStyle(Color(0xFF3DD68C), Color(0xFF16A35F), "84÷4", 1),
    Level.EASY to TileStyle(Color(0xFF5CB8FF), Color(0xFF2F7BF5), "545÷7", 2),
    Level.MEDIUM to TileStyle(Color(0xFF9A7DFF), Color(0xFF6A4CFF), "8531÷6", 3),
    Level.HARD to TileStyle(Color(0xFFFF7A93), Color(0xFFE5484D), "8531÷37", 4),
)

@Composable
fun MenuScreen(onSelect: (Screen) -> Unit) {
    val solved = Stats.solved(LocalContext.current)
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF1ECFF), Color(0xFFFFF3F8)))),
    ) {
        // ----- Header banner -----
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF7B5CFF), Color(0xFFFF6FB1))))
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painterResource(R.drawable.logo), contentDescription = null,
                modifier = Modifier.size(78.dp).shadow(8.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)),
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text("חשבון בכיף", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text("מתרגלים חילוק ארוך ✏️", fontSize = 16.sp, color = Color.White.copy(alpha = 0.92f))
                if (solved > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "⭐ פתרת $solved תרגילים",
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6A4CFF),
                        modifier = Modifier.background(Color.White, CircleShape).padding(horizontal = 12.dp, vertical = 3.dp),
                    )
                }
            }
        }

        // ----- Tiles: fill the rest of the screen -----
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("חילוק ארוך", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A2D7A))
            val levels = Level.entries
            levels.chunked(2).forEach { pair ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { lvl ->
                        val st = levelStyles.getValue(lvl)
                        Tile(
                            title = lvl.title, subtitle = lvl.desc, c1 = st.c1, c2 = st.c2,
                            big = st.sample, difficulty = st.difficulty,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) { val (a, b) = lvl.generate(); onSelect(Screen.Division(lvl, a, b)) }
                    }
                }
            }
            Text("עוד", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A2D7A))
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(
                    "תרגיל משלי", "תרגיל מהשיעורים", Color(0xFFFF7EC0), Color(0xFFD63B88),
                    big = "✏️", difficulty = 0, modifier = Modifier.weight(1f).fillMaxHeight(),
                ) { onSelect(Screen.Custom) }
                Tile(
                    "לוח הכפל", "חימום מהיר", Color(0xFFFFC04D), Color(0xFFFF8A1C),
                    big = "7×8", difficulty = 0, modifier = Modifier.weight(1f).fillMaxHeight(),
                ) { onSelect(Screen.Multiplication) }
            }
        }
    }
}

@Composable
private fun Tile(
    title: String,
    subtitle: String,
    c1: Color,
    c2: Color,
    big: String,
    difficulty: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .shadow(6.dp, shape, spotColor = c2)
            .clip(shape)
            .background(Brush.linearGradient(listOf(c1, c2)))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        // Decorative sample exercise in the corner
        LtrBox {
            Text(
                big, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
                color = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.align(Alignment.TopStart),
            )
        }
        Column(Modifier.align(Alignment.BottomStart)) {
            if (difficulty > 0) {
                Row {
                    repeat(4) { i ->
                        Box(
                            Modifier.padding(end = 4.dp).size(8.dp).background(
                                if (i < difficulty) Color.White else Color.White.copy(alpha = 0.35f), CircleShape,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(subtitle, fontSize = 13.sp, color = Color.White.copy(alpha = 0.92f), lineHeight = 16.sp)
        }
    }
}
