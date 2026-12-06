package com.sarim.khata.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.ui.theme.Palette
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * The app's message bar.
 *
 * Material's [SnackbarHost] cannot be swiped away, and the messages here are frequent
 * and short, so a bar that only leaves on a timer is in the way. This wraps the snackbar
 * in a horizontal drag: past a third of the width — or on a fast flick — it slides out
 * and dismisses.
 *
 * The timeout is set by the caller of [SnackbarHostState.showSnackbar], not here, so a
 * message always clears itself even if the user never touches it.
 */
@Composable
fun KhataSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        SwipeableSnackbar(data = data)
    }
}

@Composable
private fun SwipeableSnackbar(data: SnackbarData) {
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val screenWidth = with(LocalDensity.current) {
        LocalConfiguration.current.screenWidthDp.dp.toPx()
    }
    // A third of the screen is far enough that the gesture is unambiguous, but not so
    // far that it feels like work.
    val dismissThreshold = screenWidth / 3f

    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .graphicsLayer {
                translationX = offsetX.value
                // Fade as it leaves, so it does not just vanish at the edge.
                alpha = 1f - (abs(offsetX.value) / screenWidth).coerceIn(0f, 1f) * 0.8f
            }
            .pointerInput(data) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch {
                            offsetX.snapTo(offsetX.value + dragAmount)
                        }
                    },
                    onDragEnd = {
                        // animateTo suspends, so it has to run in the remembered scope
                        // rather than directly in this gesture callback.
                        scope.launch {
                            if (abs(offsetX.value) > dismissThreshold) {
                                val target = if (offsetX.value > 0) screenWidth else -screenWidth
                                offsetX.animateTo(target, androidx.compose.animation.core.tween(160))
                                data.dismiss()
                            } else {
                                offsetX.animateTo(0f, androidx.compose.animation.core.tween(140))
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch { offsetX.animateTo(0f, androidx.compose.animation.core.tween(140)) }
                    },
                )
            },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.inverseSurface)
                .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = data.visuals.message,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.weight(1f),
            )
            data.visuals.actionLabel?.let { label ->
                TextButton(onClick = { data.performAction() }) {
                    Text(
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Palette.Gave,
                    )
                }
            }
        }
    }
}
