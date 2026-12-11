package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.LocalizationProvider
import com.example.ui.theme.TallyCyanRefraction
import com.example.ui.theme.TallyEmeraldGreen

private fun accessibleContentOn(background: Color): Color {
    return if (background.luminance() > 0.25f) Color(0xFF0F172A) else Color.White
}

@Composable
fun AnimatedBalanceText(
    amount: Double,
    currencySymbol: String,
    useBengaliDigits: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    prefix: String = "",
    fontWeight: FontWeight = FontWeight.Bold
) {
    var startValue by remember { mutableDoubleStateOf(amount) }
    var targetValue by remember { mutableDoubleStateOf(amount) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(amount) {
        if (targetValue != amount) {
            val currentVal = startValue + (targetValue - startValue) * progress.value
            startValue = currentVal
            targetValue = amount
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
        }
    }

    val displayAmount = if (progress.value >= 1f) {
        amount
    } else {
        startValue + (targetValue - startValue) * progress.value
    }

    Text(
        text = "$prefix${LocalizationProvider.formatAmount(displayAmount, currencySymbol, useBengaliDigits)}",
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun LiquidGlassBackdrop(
    useDarkGlass: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgBrush = if (useDarkGlass) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0B1120),
                Color(0xFF0F172A),
                Color(0xFF131D33)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF0F7FF),
                Color(0xFFF6F8FC),
                Color(0xFFF1F5F9)
            )
        )
    }
    val glowBrush = if (useDarkGlass) {
        Brush.radialGradient(
            colors = listOf(
                TallyCyanRefraction.copy(alpha = 0.14f),
                TallyEmeraldGreen.copy(alpha = 0.06f),
                Color.Transparent
            ),
            center = Offset(240f, 120f),
            radius = 900f
        )
    } else {
        Brush.radialGradient(
            colors = listOf(
                TallyCyanRefraction.copy(alpha = 0.11f),
                Color(0xFF60A5FA).copy(alpha = 0.06f),
                Color.Transparent
            ),
            center = Offset(220f, 100f),
            radius = 850f
        )
    }
    val onBgColor = MaterialTheme.colorScheme.onBackground

    CompositionLocalProvider(LocalContentColor provides onBgColor) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(bgBrush)
                .background(glowBrush)
        ) {
            content()
        }
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    useDarkGlass: Boolean = false,
    accentTint: Color = TallyCyanRefraction,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_scale"
    )

    val shape: Shape = RoundedCornerShape(cornerRadius)
    val surfaceBrush = if (useDarkGlass) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF233044),
                Color(0xFF1A2538)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White,
                Color(0xFFF9FBFF)
            )
        )
    }
    val onSurfaceColor = if (useDarkGlass) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val borderBrush = if (useDarkGlass) {
        Brush.linearGradient(
            colors = listOf(
                accentTint.copy(alpha = 0.35f),
                Color(0xFF334155)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                accentTint.copy(alpha = 0.28f),
                Color(0xFFE2E8F0)
            )
        )
    }

    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = accentTint),
            role = Role.Button,
            onClick = onClick
        )
    } else {
        Modifier
    }

    CompositionLocalProvider(LocalContentColor provides onSurfaceColor) {
        Box(
            modifier = taggedModifier
                .scale(scale)
                .shadow(
                    elevation = if (useDarkGlass) 8.dp else 4.dp,
                    shape = shape,
                    ambientColor = accentTint.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = if (useDarkGlass) 0.35f else 0.10f)
                )
                .clip(shape)
                .background(surfaceBrush)
                .border(width = 1.dp, brush = borderBrush, shape = shape)
                .then(clickableModifier),
            content = content
        )
    }
}

@Composable
fun SpringyLiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = TallyCyanRefraction,
    secondaryColor: Color = accentColor,
    contentColor: Color = accessibleContentOn(accentColor),
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    testTag: String? = null,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "button_scale"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val taggedMod = if (testTag != null) modifier.testTag(testTag) else modifier
    val bgModifier = if (secondaryColor != accentColor) {
        Modifier.background(Brush.horizontalGradient(listOf(accentColor, secondaryColor)))
    } else {
        Modifier.background(accentColor)
    }

    Box(
        modifier = taggedMod
            .scale(scale)
            .shadow(
                elevation = if (isPressed) 2.dp else 6.dp,
                shape = shape,
                ambientColor = accentColor.copy(alpha = 0.25f),
                spotColor = accentColor.copy(alpha = 0.25f)
            )
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .then(bgModifier)
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = 0.24f),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = contentColor.copy(alpha = 0.25f)),
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content
            )
        }
    }
}

@Composable
fun LiquidFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    useDarkGlass: Boolean,
    accentColor: Color = TallyCyanRefraction,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    testTag: String? = null
) {
    val shape = RoundedCornerShape(50)
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            accentColor
        } else {
            if (useDarkGlass) Color(0xFF334155) else Color(0xFFE2E8F0)
        },
        animationSpec = tween(durationMillis = 220),
        label = "chip_bg"
    )

    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            accentColor
        } else {
            if (useDarkGlass) Color(0xFF475569) else Color(0xFFCBD5E1)
        },
        animationSpec = tween(durationMillis = 220),
        label = "chip_border"
    )

    val textColor by animateColorAsState(
        targetValue = if (selected) {
            accessibleContentOn(accentColor)
        } else {
            if (useDarkGlass) Color(0xFFF8FAFC) else Color(0xFF0F172A)
        },
        animationSpec = tween(durationMillis = 220),
        label = "chip_text"
    )

    val chipScale by animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chip_scale"
    )

    val taggedMod = if (testTag != null) modifier.testTag(testTag) else modifier

    CompositionLocalProvider(LocalContentColor provides textColor) {
        Row(
            modifier = taggedMod
                .scale(chipScale)
                .defaultMinSize(minHeight = 48.dp)
                .clip(shape)
                .background(bgColor)
                .border(1.dp, borderColor, shape)
                .selectable(
                    selected = selected,
                    role = Role.Tab,
                    onClick = onClick
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
