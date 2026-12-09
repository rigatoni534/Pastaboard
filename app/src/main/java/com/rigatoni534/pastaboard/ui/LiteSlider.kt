package com.rigatoni534.pastaboard.ui

import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Pastaboard Lite: the Material 3 version that still runs on Android 6 has no slider that takes a
 * [SliderState] together with change callbacks, so this keeps the app's state-based call sites and
 * draws the same Material slider from the state's value, range and steps.
 */
@Composable
fun Slider(
    state: SliderState,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) = androidx.compose.material3.Slider(
    value = state.value,
    onValueChange = onValueChange,
    modifier = modifier,
    enabled = enabled,
    valueRange = state.valueRange,
    steps = state.steps,
    onValueChangeFinished = onValueChangeFinished,
)
