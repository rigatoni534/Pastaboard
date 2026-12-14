package com.rigatoni534.pastaboard.ime.tools

import com.rigatoni534.pastaboard.ime.frosted
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.LocalKeyHaptics

/**
 * Fresh items offered in the toolbar: something you just copied, or a screenshot you just took.
 * Tap to paste / insert, × to dismiss, swipe a copy right to quick paste.
 */
@Composable
fun ToolbarChips(
    clip: ClipItem?,
    screenshot: FreshScreenshot?,
    quick: QuickPasteOptions,
    onPasteClip: () -> Unit,
    onQuickPasteClip: () -> Unit,
    onDismissClip: () -> Unit,
    onInsertScreenshot: () -> Unit,
    onDismissScreenshot: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(ToolbarHeight),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (screenshot != null) {
            Chip(Modifier.weight(1f), onClick = onInsertScreenshot, onDismiss = onDismissScreenshot) {
                val thumb = screenshot.thumbnail
                if (thumb != null) {
                    Image(thumb, "Screenshot", Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
                } else {
                    Icon(painterResource(R.drawable.ms_add), null, Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("Screenshot", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
        if (clip != null) {
            QuickPasteSwipe(quick.swipe, quick.canSend, RoundedCornerShape(19.dp), onQuickPasteClip, Modifier.weight(1f)) {
                Chip(Modifier.fillMaxWidth(), onClick = if (quick.onTap) onQuickPasteClip else onPasteClip, onDismiss = onDismissClip) {
                    Icon(painterResource(R.drawable.ms_content_paste), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(clip.text.replace('\n', ' '), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Chip(modifier: Modifier, onClick: () -> Unit, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalKeyHaptics.current
    Row(
        modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .frosted(colors.secondaryContainer, RoundedCornerShape(19.dp))
            .clickable {
                haptics?.tap()
                onClick()
            }
            .padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { content() }
        Box(
            Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ms_close), "Dismiss", Modifier.size(16.dp), tint = colors.onSecondaryContainer)
        }
    }
}
