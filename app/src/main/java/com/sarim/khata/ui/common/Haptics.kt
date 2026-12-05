package com.sarim.khata.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Haptics in one place so they can be switched off with reduce-motion. */
class Haptics(
    private val enabled: Boolean,
    private val scope: CoroutineScope,
    private val perform: (HapticFeedbackType) -> Unit,
) {
    fun tap() {
        if (enabled) perform(HapticFeedbackType.TextHandleMove)
    }

    fun confirm() {
        if (enabled) perform(HapticFeedbackType.LongPress)
    }

    fun reject() {
        if (enabled) perform(HapticFeedbackType.LongPress)
    }
}

@Composable
fun rememberHaptics(enabled: Boolean): Haptics {
    val feedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    return Haptics(enabled, scope) { type -> scope.launch { feedback.performHapticFeedback(type) } }
}
