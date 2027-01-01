package com.gympr.app.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.gympr.app.R
import com.gympr.app.navigation.Routes
import com.gympr.app.ui.theme.*

@Composable
fun Masthead(title: String, navigate: (String) -> Unit, portrait: Boolean = false,
    owner: Boolean = false, greeting: Boolean = false, subtitle: String? = null) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val full = maxWidth + Gutter * 2
        Box(Modifier.matchParentSize().requiredWidth(full).clip(RectangleShape)) {
            Image(painterResource(if (portrait) R.drawable.athlete else R.drawable.rack), null,
                if (portrait) Modifier.align(Alignment.TopEnd).fillMaxWidth(.66f).fillMaxHeight() else Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                alignment = if (portrait) Alignment.TopEnd else Alignment.CenterEnd)
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                0f to Background, .35f to Background, .52f to Background.copy(.64f),
                .72f to Background.copy(.04f), .89f to Color.Transparent,
                1f to if (portrait) Background else Background.copy(.2f))).background(Brush.verticalGradient(
                0f to Background, .16f to Color.Transparent, .72f to Color.Transparent, 1f to Background)))
        }
        Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.gym_mark), null, Modifier.size(26.dp, 19.dp))
                Text("GymPR", Modifier.padding(start = 6.dp), style = brandType(19, 700, 24, -.5f))
                if (owner) Text("Owner", Modifier.padding(start = 12.dp)
                    .background(SurfaceCard, CircleShape).padding(horizontal = 12.dp, vertical = 4.dp),
                    style = type(13, 500))
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { navigate(Routes.REMINDERS) },
                    modifier = Modifier.background(Background.copy(.46f), CircleShape)) {
                    Icon(Icons.Outlined.Notifications, "Notifications and reminders", tint = TextPrimary)
                }
            }
            Spacer(Modifier.height(if (portrait) 24.dp else 16.dp))
            if (greeting) Text("Welcome back,", style = type(15), color = TextSecondary)
            Text(title, Modifier.fillMaxWidth(if (portrait) .6f else .8f).semantics { heading() },
                style = brandType(if (greeting) 27 else 30, 700, 34, -.9f), color = TextPrimary)
            subtitle?.let {
                Text(it, Modifier.fillMaxWidth(.75f).padding(top = 4.dp), style = type(14), color = TextPrimary)
            }
        }
    }
}

@Composable
fun Segments(labels: List<String>, selected: Int, color: Color = AccentLime, select: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(SurfaceCard).selectableGroup()) {
        labels.forEachIndexed { index, name ->
            val active = index == selected
            Box(Modifier.weight(1f).clip(CircleShape).background(if (active) color else SurfaceCard)
                .selectable(active, role = Role.Tab) { select(index) }.heightIn(min = Target)
                .padding(8.dp), contentAlignment = Alignment.Center) {
                Text(name, color = if (active) Ink else TextPrimary, style = type(15, 500))
            }
        }
    }
}
