package com.rigatoni534.pastaboard.ime.tools

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import com.rigatoni534.pastaboard.ime.frosted
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.sp
import com.rigatoni534.pastaboard.ime.LocalKeyHaptics
import com.rigatoni534.pastaboard.text.Suggestions

/**
 * Three suggestions while you type. The middle one is the best guess; when it will be applied
 * automatically on space it's highlighted, and the left one keeps exactly what you typed.
 */
@Composable
fun SuggestionStrip(suggestions: Suggestions, onPick: (String) -> Unit, onEmoji: (String) -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalKeyHaptics.current
    val motion = MaterialTheme.motionScheme
    Row(Modifier.fillMaxWidth().height(ToolbarHeight), verticalAlignment = Alignment.CenterVertically) {
        // Only emoji to offer (between words): they get the whole strip.
        val words = if (suggestions.words.all { it.isEmpty() }) emptyList() else suggestions.words
        if (words.isEmpty()) Spacer(Modifier.weight(1f))
        words.forEachIndexed { i, word ->
            if (i > 0) {
                Box(Modifier.width(1.dp).height(20.dp).background(colors.outlineVariant))
            }
            val isAuto = i == 1 && suggestions.autocorrect != null && word == suggestions.autocorrect
            // The autocorrect highlight fades in and out instead of blinking.
            val chip by animateColorAsState(
                if (isAuto) colors.secondaryContainer else colors.surfaceContainer,
                motion.fastEffectsSpec(),
                label = "suggestionChip",
            )
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.92f else 1f, motion.fastSpatialSpec(), label = "suggestionPress")
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .frosted(chip, RoundedCornerShape(18.dp))
                    .clickable(interactionSource = interaction, indication = ripple(), enabled = word.isNotEmpty()) {
                        haptics?.tap()
                        onPick(word)
                    },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = word,
                    // New words rise into place; old ones fade where they are.
                    transitionSpec = {
                        (slideInVertically(motion.fastSpatialSpec()) { it / 3 } + fadeIn(motion.fastEffectsSpec()))
                            .togetherWith(fadeOut(motion.fastEffectsSpec()))
                            .using(SizeTransform(clip = false))
                    },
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
        suggestions.emoji.forEach { e ->
            Box(
                Modifier.width(40.dp).fillMaxHeight().clip(CircleShape).clickable {
                    haptics?.tap()
                    onEmoji(e)
                },
                contentAlignment = Alignment.Center,
            ) { Text(e, style = com.rigatoni534.pastaboard.ime.emoji.EmojiFont.style(22.sp)) }
        }
        if (words.isEmpty()) Spacer(Modifier.weight(1f))
    }
}
