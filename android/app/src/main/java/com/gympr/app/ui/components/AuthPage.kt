package com.gympr.app.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import com.gympr.app.R
import com.gympr.app.ui.screens.register.RegisterViewModel
import com.gympr.app.ui.theme.*

@Composable
fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.gym_mark), null, Modifier.size(33.dp, 24.dp))
        Spacer(Modifier.width(6.dp))
        Text("GymPR", style = brandType(25, 800, 28, -0.8f), color = TextPrimary)
    }
}

@Composable
private fun Hero(register: Boolean, width: Dp, height: Dp) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val unit = (width / 411.dp).coerceIn(.8f, 1.15f)
    Box(Modifier.fillMaxWidth().heightIn(min = height).background(
        Brush.verticalGradient(listOf(Background, Color(0xFF191919))))) {
        Box(Modifier.matchParentSize().clip(RectangleShape)) {
            Image(painterResource(R.drawable.athlete), null, Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop, alignment = Alignment.TopEnd)
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(Brush.horizontalGradient(0f to Background.copy(.75f),
                    .38f to Background.copy(.35f), .6f to Color.Transparent))
                if (!register && h in w * .85f..w * 1.08f) {
                    drawLine(AccentLime, Offset(.883f * w, .518f * w), Offset(1.015f * w, .454f * w), w * .014f)
                    drawLine(Brush.horizontalGradient(listOf(Color(0xFF303220), Color(0xFF5B6A1D)),
                        w * .32f, w * .53f), Offset(.32f * w, h), Offset(.537f * w, h - .176f * w), w * .013f)
                }
            }
        }
        Column(Modifier.padding(start = width * .09f, end = width * .395f,
            top = maxOf(top + 14.dp, height - (if (register) 110.dp else 315.dp) * unit),
            bottom = 15.dp * unit)) {
            Brand()
            Spacer(Modifier.height((if (register) 18.dp else 39.dp) * unit))
            val size = (40 * unit).toInt()
            Text(buildAnnotatedString {
                if (register) append("Join GymPR")
                else {
                    append("Track.\nTrain.\n")
                    withStyle(SpanStyle(color = AccentLime)) { append("Hit PRs.") }
                }
            }, color = TextPrimary, style = brandType(if (register) 29 else size, 700, size - 1, -.6f),
                modifier = Modifier.semantics { heading() })
            if (!register) {
                Spacer(Modifier.height(8.dp * unit))
                Text("Log your workouts, track\nprogress and grow\nstronger.",
                    style = brandType((14 * unit).toInt(), 400, (19 * unit).toInt()),
                    color = TextSecondary)
                Spacer(Modifier.height(19.dp * unit))
                Box(Modifier.size(32.dp, 4.dp).background(AccentLime, CircleShape))
            }
        }
    }
}

@Composable
private fun AuthField(label: String, value: String, change: (String) -> Unit,
    icon: ImageVector, keyboard: KeyboardType = KeyboardType.Text, done: (() -> Unit)? = null) {
    val password = keyboard == KeyboardType.Password
    var reveal by remember { mutableStateOf(false) }
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val focus by source.collectIsFocusedAsState()
    val hide = LocalSoftwareKeyboardController.current
    BasicTextField(
        value = value, onValueChange = change, singleLine = true, interactionSource = source,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false,
            imeAction = if (done == null) ImeAction.Next else ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { hide?.hide(); done?.invoke() }),
        visualTransformation = if (password && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
        textStyle = brandType(15).copy(color = Ink), cursorBrush = SolidColor(Ink),
        modifier = Modifier.fillMaxWidth().heightIn(min = Target)
            .semantics { contentDescription = label }
            .border(if (focus) 1.5.dp else 1.dp, if (focus) Graphite else Hairline, CircleShape)
    ) { inner ->
        Row(Modifier.padding(start = 18.dp, end = if (password) 2.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(24.dp), tint = Graphite)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(label, style = brandType(14), color = Graphite)
                inner()
            }
            if (password) IconButton({ reveal = !reveal }) {
                Icon(if (reveal) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    if (reveal) "Hide password" else "Show password", tint = Graphite)
            }
        }
    }
}

@Composable
private fun AuthTabs(register: Boolean, switch: () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        HorizontalDivider(Modifier.align(Alignment.BottomCenter), color = Hairline)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("Log In", "Create Account").forEachIndexed { i, name ->
                val active = register == (i == 1)
                Column(Modifier.width(IntrinsicSize.Max)
                    .selectable(active, role = Role.Tab, onClick = { if (!active) switch() })) {
                    Text(name, style = brandType(18, if (active) 800 else 400, 24, -.6f),
                        color = if (active) Ink else Graphite,
                        modifier = Modifier.padding(horizontal = 17.dp, vertical = 14.dp))
                    if (active) Box(Modifier.fillMaxWidth().height(4.dp).background(AccentLime, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun SocialOptions(explain: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = Hairline)
        Text("or continue with", Modifier.padding(horizontal = 18.dp), style = brandType(14), color = Graphite)
        HorizontalDivider(Modifier.weight(1f), color = Hairline)
    }
    Spacer(Modifier.height(15.dp))
    Row(Modifier.fillMaxWidth(.81f), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        for ((name, logo) in listOf("Google" to R.drawable.google_g, "Apple" to R.drawable.apple)) {
            OutlinedButton(onClick = { explain("$name sign-in") },
                border = BorderStroke(1.dp, Hairline), shape = RoundedCornerShape(19.dp),
                modifier = Modifier.weight(1f).heightIn(min = 51.dp)) {
                Image(painterResource(logo), "Why $name sign-in is unavailable", Modifier.size(27.dp))
            }
        }
    }
}

@Composable
fun AuthPage(register: Boolean, email: String, changeEmail: (String) -> Unit, password: String,
    changePassword: (String) -> Unit, loading: Boolean, error: String?, submit: () -> Unit,
    switch: () -> Unit, registration: RegisterViewModel? = null) {
    var explanation by remember { mutableStateOf<String?>(null) }
    val model = registration?.uiState?.collectAsState()?.value
    val keyboard = LocalSoftwareKeyboardController.current
    val navigate = { keyboard?.hide(); if (!loading) switch() }
    val submitForm = { keyboard?.hide(); submit() }
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(
        WindowInsetsSides.Horizontal)), contentAlignment = Alignment.TopCenter) {
        val width = minOf(maxWidth, 530.dp)
        val hero = if (register) 202.dp else minOf(width, maxHeight - 513.dp).coerceAtLeast(width * .85f)
        Column(Modifier.width(width).verticalScroll(rememberScrollState()).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Hero(register, width, hero)
            Box(Modifier.background(Background)) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(56.dp, 38.dp, 52.dp, 0.dp))
                    .background(Ivory).padding(horizontal = width * .073f).padding(top = 13.dp, bottom = 29.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    AuthTabs(register, navigate)
                    Spacer(Modifier.height(25.dp))
                    if (model != null) {
                        Row(Modifier.fillMaxWidth().background(Hairline, CircleShape).padding(3.dp)) {
                            for (owner in listOf(false, true)) {
                                val active = owner == model.isOwner
                                Box(Modifier.weight(1f).clip(CircleShape)
                                    .background(if (active) Ink else Color.Transparent)
                                    .selectable(active, role = Role.RadioButton,
                                        onClick = { registration.onOwnerChange(owner) })
                                    .heightIn(min = Target), contentAlignment = Alignment.Center) {
                                    Text(if (owner) "Gym owner" else "Member", style = brandType(14, 700),
                                        color = if (active) AccentLime else Ink)
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        AuthField("Full name", model.name, registration::onNameChange, Icons.Outlined.Person)
                        Spacer(Modifier.height(10.dp))
                    }
                    AuthField("Email address", email, changeEmail, Icons.Outlined.Mail, KeyboardType.Email)
                    Spacer(Modifier.height(10.dp))
                    AuthField("Password", password, changePassword, Icons.Outlined.Lock,
                        KeyboardType.Password, if (model?.isOwner == true) null else submitForm)
                    if (model != null) {
                        Text("At least 12 characters", style = brandType(13), color = Graphite,
                            modifier = Modifier.align(Alignment.Start).padding(12.dp))
                        if (model.isOwner) {
                            AuthField("Gym name", model.gymName, registration::onGymNameChange,
                                Icons.Outlined.FitnessCenter)
                            Spacer(Modifier.height(10.dp))
                            AuthField("Gym address (optional)", model.gymAddress,
                                registration::onGymAddressChange, Icons.Outlined.Place, done = submitForm)
                            Spacer(Modifier.height(18.dp))
                        }
                    } else {
                        Box(Modifier.align(Alignment.End).clickable(role = Role.Button) {
                            explanation = "Password recovery"
                        }.heightIn(min = Target), contentAlignment = Alignment.Center) {
                            Text("Forgot password?", style = brandType(14), color = Graphite)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (error != null) Text(error, style = brandType(14, 600), color = Color(0xFF9B2525),
                        modifier = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    Button(onClick = submitForm, enabled = !loading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = Target).testTag("auth-submit"),
                        colors = ButtonDefaults.buttonColors(disabledContainerColor = Hairline)) {
                        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Ink)
                        else {
                            Text(if (register) "Create Account" else "Log In", style = brandType(18, 800, 24, -.5f))
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null)
                        }
                    }
                    if (!register) {
                        Spacer(Modifier.height(19.dp))
                        SocialOptions { explanation = it }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().background(Ivory)
                .background(Background, RoundedCornerShape(topStart = 49.dp))
                .clickable(role = Role.Button, onClick = navigate)
                .heightIn(min = 51.dp).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center) {
                Text(buildAnnotatedString {
                    append(if (register) "Already a member? " else "New to GymPR? ")
                    withStyle(SpanStyle(color = AccentLime, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)) {
                        append(if (register) "Log in" else "Create an account")
                    }
                }, style = brandType(15), color = TextPrimary)
            }
        }
    }
    explanation?.let { title ->
        AlertDialog(onDismissRequest = { explanation = null }, title = { Text(title) },
            text = { Text(if (title == "Password recovery")
                "GymPR doesn’t offer password resets in the app. Contact your gym for help."
                else "$title isn’t available in GymPR. Use your email address and password to log in.") },
            confirmButton = { TextButton({ explanation = null }) { Text("Got it") } })
    }
}
