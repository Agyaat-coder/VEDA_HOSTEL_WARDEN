package com.devesh.vedahostelwarden.ui.components
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import com.devesh.vedahostelwarden.R
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Indigo = Color(0xFF101451)
private val Mint = Color(0xFF9FFCCA)

@Composable
internal fun PremiumBrand(action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(26.dp, 22.dp)) {
            val w = size.width
            val h = size.height
            drawPath(Path().apply {
                moveTo(0f, 0f); lineTo(w*.34f, 0f); lineTo(w*.67f, h); lineTo(w*.33f,h); close()
            }, Color(0xFF315DF7))
            drawPath(Path().apply {
                moveTo(w*.66f, 0f); lineTo(w,0f); lineTo(w*.67f,h); lineTo(w*.33f,h); close()
            }, Color(0xFF159AFF))
        }
        Text("VEDA", Modifier.padding(start = 6.dp).weight(1f), fontWeight = FontWeight.Bold,
            fontSize = 21.sp, color = MaterialTheme.colorScheme.onBackground)
        action()
    }
}

@Composable
internal fun PremiumSession(title: String, time: String, live: Boolean,
    content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        color = Indigo, contentColor = Color.White) {
        Column(Modifier.padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1.2f)) {
                    if (live) Text("●  Open now", color = Mint, fontSize = 14.sp)
                    Text(title, Modifier.padding(vertical = 6.dp), fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 26.sp)
                    if (time.isNotBlank()) Text(time, color = Color.White, fontSize = 14.sp)
                }
                Image(painterResource(R.drawable.veda_facade), null,
                    Modifier.weight(1f).height(118.dp))
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
internal fun PremiumAction(label: String, enabled: Boolean = true, action: () -> Unit) {
    val presses = remember { MutableInteractionSource() }
    Button(onClick = action, interactionSource = presses, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).pressMotion(presses),
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Indigo,
            disabledContainerColor = Color.White.copy(alpha = .8f), disabledContentColor = Indigo)) {
        Text(label, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

@Composable
internal fun PremiumGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(title, Modifier.padding(vertical = 9.dp), fontSize = 21.sp, fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
internal fun PremiumRow(label: String, value: String, detail: String = "",
    leading: @Composable () -> Unit = {}, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = action).heightIn(min = 60.dp)
        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        leading()
        Column(Modifier.weight(1f)) {
            val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = .74f)
            Text(label, color = muted, fontSize = 13.sp)
            Text(value, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            if (detail.isNotBlank()) Text(detail, color = muted, fontSize = 14.sp)
        }
        Text("›", fontSize = 24.sp)
    }
}

@Composable
internal fun AttendanceSplit(present: Int, absent: Int, pending: Int) {
    if (present + absent + pending == 0) return
    val parts = listOf(Triple("Present", present, Color(0xFF9FFCCA)),
        Triple("Absent", absent, Color(0xFFFF989F)), Triple("Unmarked", pending, Color(0xFFFFDA74)))
    Row(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))) {
        parts.forEach { (_, count, tint) ->
            if (count > 0) Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(tint))
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        parts.forEach { (label, count, tint) ->
            Column(Modifier.weight(1f)) {
                Text("●  $count", color = tint, fontWeight = FontWeight.Bold)
                Text(label, fontSize = 13.sp)
            }
        }
    }
}

@Composable
internal fun CampusHeader(role: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        color = Indigo, contentColor = Color.White) {
        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("VEDA", fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp)
                Text(role, fontSize = 15.sp, color = Color(0xFFD7DFFF))
            }
            Image(painterResource(R.drawable.veda_facade), null, Modifier.weight(1.25f).height(96.dp))
        }
    }
}
