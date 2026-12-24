package com.anjaz.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import com.anjaz.app.ui.motion.MotionSpecs
import com.anjaz.app.ui.motion.pressScale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anjaz.app.ui.theme.Anjaz
import com.anjaz.app.ui.theme.Display
import kotlin.math.cos
import kotlin.math.sin

enum class Tone { Neutral, Success, Warning, Danger }

@Composable
fun toneColors(tone: Tone): Pair<Color, Color> {
    val c = Anjaz.colors
    return when (tone) {
        Tone.Neutral -> c.mute.copy(alpha = .14f) to c.mute
        Tone.Success -> c.emerald.copy(alpha = .18f) to c.emeraldDeep
        Tone.Warning -> c.amber.copy(alpha = .22f) to c.amberDeep
        Tone.Danger -> c.red.copy(alpha = .16f) to c.redDeep
    }
}

@Composable
fun Tag(text: String, tone: Tone = Tone.Neutral, modifier: Modifier = Modifier) {
    val (bg, fg) = toneColors(tone)
    Text(
        text, color = fg, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false,
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 10.dp, vertical = 2.dp),
    )
}

@Composable
fun AnjazCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val c = Anjaz.colors
    val src = remember { MutableInteractionSource() }
    val base = (if (onClick != null) modifier.pressScale(src) else modifier).clip(RoundedCornerShape(18.dp)).background(c.card)
        .border(BorderStroke(1.dp, c.line), RoundedCornerShape(18.dp))
    Box(if (onClick != null) base.clickable(src, ripple(), onClick = onClick) else base) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) { content() }
    }
}

@Composable
fun AnjazIcon(icon: ImageVector, tint: Color, size: Dp = 24.dp, description: String? = null) {
    Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(size))
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, emerald: Boolean = true, enabled: Boolean = true) {
    val c = Anjaz.colors
    val bg = if (emerald) c.emerald else c.navy
    val fg = if (emerald) c.onEmerald else c.onNavy
    val src = remember { MutableInteractionSource() }
    Box(
        modifier.fillMaxWidth().pressScale(src).heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp))
            .background(if (enabled) bg else c.line)
            .clickable(src, ripple(), enabled = enabled, onClick = onClick)
            .semantics { role = Role.Button }.padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (enabled) fg else c.mute, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Anjaz.colors
    val shape = RoundedCornerShape(18.dp)
    val src = remember { MutableInteractionSource() }
    Box(
        modifier.fillMaxWidth().pressScale(src).heightIn(min = 48.dp).clip(shape).border(BorderStroke(1.dp, c.line), shape)
            .clickable(src, ripple(), onClick = onClick).semantics { role = Role.Button }.padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = c.ink, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun KpiCard(value: String, label: String, tone: Tone, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = Anjaz.colors
    val color = when (tone) { Tone.Warning -> c.amberDeep; Tone.Danger -> c.redDeep; else -> if (c.dark) c.ink else c.navy }
    val src = remember { MutableInteractionSource() }
    Column(
        modifier.pressScale(src).clip(RoundedCornerShape(16.dp)).background(c.card).border(BorderStroke(1.dp, c.line), RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(src, ripple(), role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedNumber(value, color, MaterialTheme.typography.titleLarge, Modifier.fillMaxWidth())
        FitText(label, c.mute, MaterialTheme.typography.labelSmall, Modifier.fillMaxWidth(), minSize = 7.sp)
    }
}

@Composable
fun ProgressRing(progress: Float, modifier: Modifier = Modifier, stroke: Dp = 12.dp, track: Color, ring: Color, square: Color) {
    Canvas(modifier) {
        val w = stroke.toPx()
        val inset = w / 2 + 6.dp.toPx()
        val sz = Size(size.width - inset * 2, size.height - inset * 2)
        drawArc(track, -90f, 360f, false, Offset(inset, inset), sz, style = Stroke(w))
        val sweep = 360f * progress.coerceIn(0f, 1f)
        if (sweep > 0f) drawArc(ring, -90f, sweep, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
        val r = sz.width / 2
        val a = Math.toRadians((-90f + sweep).toDouble())
        val cx = size.width / 2 + (r * cos(a)).toFloat()
        val cy = size.height / 2 + (r * sin(a)).toFloat()
        val s = w * 1.3f
        rotate(-8f, Offset(cx, cy)) {
            drawRoundRect(square, Offset(cx - s / 2, cy - s / 2), Size(s, s), androidx.compose.ui.geometry.CornerRadius(s * .28f))
        }
    }
}

data class NavItem(val route: String, val label: String, val icon: ImageVector, val badge: Int = 0)

@Composable
fun GlassNavBar(items: List<NavItem>, selected: String, onSelect: (String) -> Unit, onFab: () -> Unit, fabIcon: ImageVector, fabLabel: String, modifier: Modifier = Modifier, fabColor: Color? = null) {
    val c = Anjaz.colors
    val fabSrc = remember { MutableInteractionSource() }
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp).padding(bottom = 10.dp), contentAlignment = Alignment.BottomCenter) {
        val shape = RoundedCornerShape(26.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).shadow(14.dp, shape, ambientColor = c.navy.copy(.25f), spotColor = c.navy.copy(.25f))
                .clip(shape).background(c.card.copy(alpha = .94f)).border(BorderStroke(1.dp, c.line), shape).padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically,
        ) {
            val half = items.size / 2
            items.forEachIndexed { i, item ->
                if (i == half) Spacer(Modifier.width(60.dp))
                NavButton(item, item.route == selected) { onSelect(item.route) }
            }
        }
        Box(
            Modifier.padding(bottom = 26.dp).size(64.dp).pressScale(fabSrc, .92f).shadow(14.dp, RoundedCornerShape(22.dp), ambientColor = c.emerald, spotColor = c.emerald)
                .clip(RoundedCornerShape(22.dp)).background(fabColor ?: c.emerald).clickable(fabSrc, ripple(), onClick = onFab)
                .semantics { contentDescription = fabLabel; role = Role.Button },
            contentAlignment = Alignment.Center,
        ) { AnjazIcon(fabIcon, c.onEmerald, 28.dp) }
    }
}

@Composable
private fun NavButton(item: NavItem, selected: Boolean, onClick: () -> Unit) {
    val c = Anjaz.colors
    val tint = if (selected) (if (c.dark) c.ink else c.navy) else c.mute
    Column(
        Modifier.width(62.dp).heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
            .semantics { role = Role.Tab; this.selected = selected; contentDescription = item.label + if (item.badge > 0) "، ${item.badge} جديد" else "" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(24.dp)) {
            AnjazIcon(item.icon, tint)
            if (item.badge > 0) {
                Text(
                    com.anjaz.app.ui.theme.ltr(if (item.badge > 9) "9+" else item.badge.toString()), color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = with(LocalDensity.current) { 10.dp.toSp() }, lineHeight = with(LocalDensity.current) { 14.dp.toSp() }, fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 14.dp, y = (-2).dp).clip(RoundedCornerShape(8.dp)).background(c.redBadge).padding(horizontal = 5.dp),
                )
            }
        }
        FitText(item.label, tint, MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium), Modifier.fillMaxWidth(), minSize = 7.sp)
        val on by animateFloatAsState(if (selected) 1f else 0f, if (rememberReduceMotion()) snap() else MotionSpecs.enter(), label = "tab")
        Box(Modifier.padding(top = 1.dp).size(18.dp, 3.dp).graphicsLayer { scaleX = on }.clip(RoundedCornerShape(2.dp)).background(c.emerald))
    }
}

@Composable
fun SectionTitle(title: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Text(title, color = Anjaz.colors.ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
        if (trailing != null) Text(trailing, color = Anjaz.colors.mute, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Anjaz.colors.navy.let { if (Anjaz.colors.dark) Anjaz.colors.ink else it }, fontFamily = Display, style = MaterialTheme.typography.titleLarge, modifier = modifier)
}

@Composable
fun EmptyState(icon: ImageVector, title: String, hint: String, modifier: Modifier = Modifier) {
    val c = Anjaz.colors
    Column(modifier.fillMaxWidth().padding(top = 48.dp, start = 24.dp, end = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(c.card).border(BorderStroke(1.dp, c.line), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
            AnjazIcon(icon, c.mute, 32.dp)
        }
        Text(title, color = c.ink, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(hint, color = c.mute, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}
