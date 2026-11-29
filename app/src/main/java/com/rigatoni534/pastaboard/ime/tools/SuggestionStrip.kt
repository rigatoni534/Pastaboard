package com.rigatoni534.pastaboard.ime.tools

import com.rigatoni534.pastaboard.ime.frosted
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.ime.LocalKeyHaptics
import com.rigatoni534.pastaboard.text.Suggestions

/**
 * Three suggestions while you type. The middle one is the best guess; when it will be applied
 * automatically on space it's highlighted, and the left one keeps exactly what you typed.
 */
@Composable
fun SuggestionStrip(suggestions: Suggestions, onPick: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalKeyHaptics.current
    val motion = MaterialTheme.motionScheme
    Row(Modifier.fillMaxWidth().height(ToolbarHeight), verticalAlignment = Alignment.CenterVertically) {
        suggestions.words.forEachIndexed { i, word ->
            if (i > 0) {
                Box(Modifier.width(1.dp).height(20.dp).background(colors.outlineVariant))
            }
            val isAuto = i == 1 && suggestions.autocorrect != null && word == suggestions.autocorrect
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .frosted(if (isAuto) colors.secondaryContainer else colors.surfaceContainer)
                    .clickable(enabled = word.isNotEmpty()) {
                        haptics?.tap()
                        onPick(word)
                    },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = word,
                    transitionSpec = { fadeIn(motion.fastEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
                    label = "suggestion",
                ) { w ->
                    Text(
                        w,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (i == 1) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isAuto) colors.onSecondaryContainer else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
