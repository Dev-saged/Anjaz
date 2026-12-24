package com.anjaz.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.anjaz.app.ui.motion.rememberMotionEnabled
import com.anjaz.app.ui.motion.shimmer
import com.anjaz.app.ui.motion.staggeredEntrance
import com.anjaz.app.ui.theme.Anjaz

/** الدخول المتتابع لأول ظهور للشاشة فقط؛ عناصر القوائم أثناء التمرير تظهر فوراً. */
class Entrance(private val bornAt: Long) {
    fun Modifier.enter(index: Int): Modifier = staggeredEntrance(index, enabled = System.nanoTime() - bornAt < WINDOW)

    private companion object { const val WINDOW = 700_000_000L }
}

@Composable
fun rememberEntrance(): Entrance = remember { Entrance(System.nanoTime()) }

/** رقم مؤشّر يتبدّل بانزلاق قصير حين تتغيّر قيمته. */
@Composable
fun AnimatedNumber(text: String, color: Color, style: TextStyle, modifier: Modifier = Modifier, textAlign: TextAlign = TextAlign.Center) {
    if (!rememberMotionEnabled()) { FitText(text, color, style, modifier, textAlign); return }
    AnimatedContent(
        text, modifier,
        transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) using SizeTransform(clip = false) },
        label = "number",
    ) { FitText(it, color, style, Modifier.fillMaxWidth(), textAlign) }
}

/** هيكل التحميل: بطاقات تلمع مكان المحتوى القادم. */
@Composable
fun SkeletonList(count: Int = 4, height: Dp = 84.dp, modifier: Modifier = Modifier) {
    val c = Anjaz.colors
    Column(modifier.fillMaxWidth().semantics { contentDescription = "جارٍ التحميل" }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) {
            Box(Modifier.fillMaxWidth().heightIn(min = height).clip(RoundedCornerShape(18.dp)).background(c.card).shimmer(c.line.copy(alpha = .45f), c.line))
        }
    }
}
