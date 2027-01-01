package com.gympr.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gympr.app.ui.theme.*

/** The rounded dark card every section sits in. */
@Composable
fun GymprCard(
    modifier: Modifier = Modifier,
    background: Color = SurfaceCard,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PanelRadius))
            .background(background)
            .padding(16.dp),
        content = content
    )
}

/** Section heading above a group of rows. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
        modifier = modifier.semantics { heading() }
    )
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)
        .heightIn(min = Target), contentAlignment = Alignment.Center) {
        Text(text, style = type(14, if (selected) 500 else 400),
            color = if (selected) AccentLime else TextSecondary,
            modifier = Modifier.background(if (selected) AccentLimeMuted else SurfaceCard,
                RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

@Composable
fun Tabs(labels: List<String>, selected: Int, select: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        labels.forEachIndexed { index, label ->
            val active = selected == index
            Box(Modifier.width(IntrinsicSize.Max).heightIn(min = Target)
                .selectable(active, role = Role.Tab) { select(index) }, contentAlignment = Alignment.Center) {
                Text(label, color = if (active) TextPrimary else TextSecondary,
                    style = type(15, if (active) 500 else 400), modifier = Modifier.padding(vertical = 12.dp))
                if (active) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(AccentLime))
            }
        }
    }
}

@Composable
fun Choice(label: String, options: List<String>, selected: Int, modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceCard)
            .clickable(role = Role.Button, onClickLabel = "Change $label") { open = true }
            .heightIn(min = Target).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(options.getOrNull(selected) ?: label, Modifier.weight(1f), style = type(15))
            Icon(Icons.Outlined.ExpandMore, null, Modifier.size(20.dp), tint = TextSecondary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = SurfaceCard) {
            options.forEachIndexed { index, name ->
                DropdownMenuItem(text = { Text(name, color = if (selected == index) AccentLime else TextPrimary) },
                    onClick = { open = false; onSelect(index) })
            }
        }
    }
}

/** A small coloured label such as "Active" or "Fee due in 3 days". */
@Composable
fun StatusChip(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun GymprButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    secondary: Boolean = false
) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = Target),
        shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(16.dp, 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (secondary) BorderSubtle else AccentLime,
            contentColor = if (secondary) TextPrimary else Background,
            disabledContainerColor = SurfaceCard, disabledContentColor = TextSecondary
        )
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** A one-line notice at the top of a screen with a dismiss button. */
@Composable
fun InfoBanner(message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AccentLimeMuted)
            .padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = AccentLime,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
        )
        TextButton(onClick = onDismiss) { Text("OK", color = AccentLime) }
    }
}

@Composable
fun GymprTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    suffix: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
        suffix = suffix?.let { { Text(it, color = TextSecondary) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = BorderSubtle,
            unfocusedContainerColor = BorderSubtle,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedLabelColor = AccentLime,
            unfocusedLabelColor = TextSecondary,
            focusedBorderColor = AccentLime,
            unfocusedBorderColor = Color.Transparent
        ),
        modifier = modifier
    )
}

@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary,
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp)
    )
}

@Composable
fun PageTitle(title: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, color = TextPrimary,
        modifier = Modifier.padding(vertical = 4.dp).semantics { heading() })
}

@Composable
fun Metric(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, color = TextPrimary, style = MaterialTheme.typography.headlineMedium)
        Text(label, color = TextSecondary, style = type(13))
    }
}

@Composable
fun Disclosure(title: String, initiallyOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    Column {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }
            .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
            .heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = TextSecondary)
        }
        if (open) content()
    }
}

@Composable
fun BackAction(onBack: () -> Unit) {
    Row(Modifier.clickable(role = Role.Button, onClick = onBack).heightIn(min = Target),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = AccentLime)
        Text("Back", Modifier.padding(start = 8.dp), style = type(15, 600), color = TextPrimary)
    }
}
