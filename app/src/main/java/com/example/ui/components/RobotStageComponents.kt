package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppSettings
import com.example.model.AuthUserSession
import com.example.model.RobotGender
import com.example.model.WeatherSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

@Composable
fun AnimatedRobotStage(
    settings: AppSettings,
    session: AuthUserSession,
    isThinking: Boolean,
    isListening: Boolean,
    torchOn: Boolean,
    weather: WeatherSnapshot?,
    floatingActive: Boolean,
    onToggleTorch: () -> Unit,
    onOpenWeather: () -> Unit,
    onToggleFloating: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isArabic = settings.useArabicUi
    val infiniteTransition = rememberInfiniteTransition(label = "robot_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening || isThinking) 1.12f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isListening || isThinking) 650 else 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val accentColor = if (settings.robotGender == RobotGender.FEMALE) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }

    val avatarDrawable = if (settings.robotGender == RobotGender.FEMALE) {
        R.drawable.img_aya_female_avatar
    } else {
        R.drawable.img_aya_male_avatar
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_aya_stage_bg),
                contentDescription = "AYA virtual agent stage",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
                contentScale = ContentScale.Crop,
                alpha = 0.38f
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.22f))
                            )
                            Image(
                                painter = painterResource(id = avatarDrawable),
                                contentDescription = settings.robotName,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, accentColor, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = settings.robotName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = accentColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = if (isArabic) settings.robotGender.labelAr else settings.robotGender.labelEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            val statusText = when {
                                isListening -> if (isArabic) "أسمعك هسه..." else "Listening..."
                                isThinking -> if (isArabic) "جاي أفكر وأجاوبك..." else "Thinking..."
                                else -> if (isArabic) {
                                    "${settings.dialect.labelAr} • جاهزة للأوامر"
                                } else {
                                    "${settings.dialect.labelEn} • Ready"
                                }
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isListening || isThinking) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenAccount,
                            modifier = Modifier.testTag("account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = if (isArabic) "الحساب وتسجيل الدخول" else "Account",
                                tint = if (session.authSource == "GUEST") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = if (isArabic) "الإعدادات" else "Settings",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StageQuickPill(
                        icon = if (torchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                        label = if (isArabic) (if (torchOn) "الفلاش شغال" else "الفلاش") else "Flash",
                        active = torchOn,
                        onClick = onToggleTorch,
                        modifier = Modifier.testTag("torch_quick_btn")
                    )
                    StageQuickPill(
                        icon = Icons.Filled.WbSunny,
                        label = weather?.let { "${it.cityName} ${it.temperatureC.toInt()}°" }
                            ?: if (isArabic) "الطقس" else "Weather",
                        active = false,
                        onClick = onOpenWeather,
                        modifier = Modifier.testTag("weather_quick_btn")
                    )
                    StageQuickPill(
                        icon = Icons.Filled.PictureInPictureAlt,
                        label = if (isArabic) (if (floatingActive) "عائم نشط" else "عائمة") else "Float",
                        active = floatingActive,
                        onClick = onToggleFloating,
                        modifier = Modifier.testTag("floating_quick_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun StageQuickPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(16.dp),
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
fun InAppFloatingCompanionOverlay(
    visible: Boolean,
    isFlying: Boolean,
    robotName: String,
    isFemale: Boolean,
    onFeed: () -> Unit,
    onDrink: () -> Unit,
    onToggleFly: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxW = with(density) { (maxWidth - 88.dp).toPx().coerceAtLeast(100f) }
        val maxH = with(density) { (maxHeight - 160.dp).toPx().coerceAtLeast(200f) }

        var offsetX by remember { mutableFloatStateOf(32f) }
        var offsetY by remember { mutableFloatStateOf(240f) }
        var vx by remember { mutableFloatStateOf(6f) }
        var vy by remember { mutableFloatStateOf(5f) }
        var menuOpen by remember { mutableStateOf(false) }

        LaunchedEffect(isFlying, maxW, maxH) {
            while (isActive && isFlying) {
                offsetX += vx
                offsetY += vy
                if (offsetX <= 0f || offsetX >= maxW) vx = -vx
                if (offsetY <= 60f || offsetY >= maxH) vy = -vy
                offsetX = offsetX.coerceIn(0f, maxW)
                offsetY = offsetY.coerceIn(60f, maxH)
                delay(33L)
            }
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .pointerInput(maxW, maxH) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(0f, maxW)
                        offsetY = (offsetY + dragAmount.y).coerceIn(60f, maxH)
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                shadowElevation = 8.dp,
                modifier = Modifier.clickable { menuOpen = !menuOpen }
            ) {
                Column(
                    modifier = Modifier.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(
                            id = if (isFemale) R.drawable.img_aya_female_avatar else R.drawable.img_aya_male_avatar
                        ),
                        contentDescription = robotName,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Text(
                        text = robotName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AnimatedVisibility(visible = menuOpen) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onFeed) {
                            Icon(Icons.Filled.Fastfood, contentDescription = "إطعام", tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(onClick = onDrink) {
                            Icon(Icons.Filled.LocalCafe, contentDescription = "شرب", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onToggleFly) {
                            Icon(
                                Icons.Filled.FlightTakeoff,
                                contentDescription = "طيران",
                                tint = if (isFlying) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "إخفاء", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
