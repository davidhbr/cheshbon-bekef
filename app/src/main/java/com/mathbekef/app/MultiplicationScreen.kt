package com.mathbekef.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MultiplicationScreen(onBack: () -> Unit) {
    fun newPair() = (2..10).random() to (2..10).random()
    var pair by remember { mutableStateOf(newPair()) }
    var input by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<Feedback?>(null) }
    var wrong by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(0) }
    val (a, b) = pair

    fun next() {
        var p = newPair()
        while (p == pair) p = newPair()
        pair = p; input = ""; wrong = 0
    }

    Column(Modifier.fillMaxSize()) {
        Header("לוח הכפל", onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("נכונות: $correct", fontSize = 18.sp, color = GreenOk)
            Text("רצף: $streak 🔥", fontSize = 18.sp, color = Orange)
            Text("שיא: $best", fontSize = 18.sp, color = Purple)
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LtrBox { Text("$a × $b = ?", fontSize = 56.sp, fontWeight = FontWeight.ExtraBold, color = Purple) }
            AnswerBox(input, Orange)
            FeedbackText(feedback)
        }
        Spacer(Modifier.weight(1f))
        Keypad(
            onDigit = { if (input.length < 3) input = (input + it).trimStart('0').ifEmpty { "0" } },
            onDelete = { input = input.dropLast(1) },
            onOk = {
                val v = input.toIntOrNull()
                if (v != null) {
                    if (v == a * b) {
                        correct++; streak++; if (streak > best) best = streak
                        feedback = Feedback(true, "${ltr("$a × $b = ${a * b}")} נכון! ⭐")
                        next()
                    } else {
                        streak = 0; wrong++
                        if (wrong >= 2) {
                            feedback = Feedback(false, "התשובה היא ${ltr("$a × $b = ${a * b}")}. ננסה עוד אחד!")
                            next()
                        } else {
                            feedback = Feedback(false, "כמעט! נסי שוב 🙂")
                            input = ""
                        }
                    }
                }
            },
            modifier = Modifier.padding(bottom = 16.dp),
        )
    }
}
