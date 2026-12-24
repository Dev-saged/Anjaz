package com.anjaz.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anjaz.app.ui.icons.AnjazIcons
import com.anjaz.app.ui.motion.MotionSpecs
import com.anjaz.app.ui.motion.rememberHaptics
import com.anjaz.app.ui.theme.Anjaz
import com.anjaz.app.ui.theme.Display
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** التفاعل المميّز للتطبيق: حلقة شعار إنجاز تكتمل فوق الشاشة لحظة اعتماد مهمة. */
@Composable
fun ApprovalStamp(title: String?, onDone: () -> Unit) {
    if (title == null) return
    val c = Anjaz.colors
    val reduce = rememberReduceMotion()
    val haptics = rememberHaptics()
    val pop = remember(title) { Animatable(if (reduce) 1f else 0f) }
    val ring = remember(title) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(title) {
        if (!reduce) {
            launch { pop.animateTo(1f, MotionSpecs.enter()) }
            ring.animateTo(1f, androidx.compose.animation.core.tween(MotionSpecs.MaxMs))
        }
        haptics.confirm()
        delay(900)
        onDone()
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(32.dp).graphicsLayer { alpha = pop.value.coerceIn(0f, 1f); scaleX = .8f + .2f * pop.value; scaleY = scaleX }
                .clip(RoundedCornerShape(30.dp)).background(c.navy).padding(horizontal = 32.dp, vertical = 26.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                ProgressRing(ring.value, Modifier.size(112.dp), track = c.onNavy.copy(.16f), ring = c.emerald, square = c.emerald)
                AnjazIcon(AnjazIcons.Check, c.onNavy, 44.dp)
            }
            Text("تم الإنجاز", color = c.onNavy, fontFamily = Display, style = MaterialTheme.typography.titleLarge)
            Text(title, color = c.onNavy.copy(.82f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
