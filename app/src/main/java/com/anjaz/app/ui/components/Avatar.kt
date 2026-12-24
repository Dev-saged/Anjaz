package com.anjaz.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anjaz.app.ui.theme.Anjaz

/** الحرف الأول من الاسم بلون ثابت لكل شخص؛ يميّز المحادثات والحسابات بنظرة. */
@Composable
fun Avatar(name: String, size: Dp = 46.dp, icon: ImageVector? = null, onNavy: Boolean = false) {
    val c = Anjaz.colors
    val tint = if (onNavy) c.onNavy else listOf(c.emeraldDeep, c.title, c.amberDeep)[(name.hashCode() and 0x7fffffff) % 3]
    Box(Modifier.size(size).clip(RoundedCornerShape(size * .34f)).background(tint.copy(alpha = .14f)).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        if (icon != null) AnjazIcon(icon, tint, size * .5f)
        else FitText(name.trim().removePrefix("ال").take(1), tint, MaterialTheme.typography.titleLarge)
    }
}
