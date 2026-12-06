package com.sarim.khata.ui.security

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.ui.components.Hairline
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/**
 * The lock screen.
 *
 * A four-digit PIN with a numeric pad, because this is the first thing a user meets on
 * opening the app and a keyboard sliding up over a lock screen is a bad way to start.
 *
 * The PIN is never held in state longer than it takes to verify, and a wrong entry
 * shakes the dots rather than describing what was wrong.
 */
@Composable
fun LockScreen(
    title: String = "Khata is locked",
    subtitle: String = "Enter your PIN",
    error: String? = null,
    onBack: (() -> Unit)? = null,
    onSubmit: (String) -> Unit,
) {
    var entry by remember { mutableStateOf("") }

    BackHandler(enabled = onBack != null) { onBack?.invoke() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bone)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(96.dp))

        MonoLabel("PRIVATE", color = Palette.Muted, size = 9)
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            color = Palette.Ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = Palette.Muted,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(36.dp))

        // Four dots. Filled as digits are entered, and the row is what a wrong PIN
        // shakes - but only the dots, so the message underneath stays readable.
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(4) { index ->
                val filled = index < entry.length
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (filled) Palette.Ink else Palette.Faint.copy(alpha = 0.35f))
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = error.orEmpty(),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.height(20.dp),
        )

        Spacer(Modifier.height(24.dp))

        // The pad: 1-9, then a blank, 0, and backspace.
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "<"),
        )
        rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(Modifier.weight(1f).height(64.dp))
                        "<" -> Box(
                            Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { entry = entry.dropLast(1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.Backspace,
                                contentDescription = "Delete a digit",
                                tint = Palette.Muted,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        else -> Box(
                            Modifier
                                .weight(1f)
                                .height(64.dp)
                                .leafBlock(
                                    tint = Palette.Accents[2],
                                    spine = Palette.Faint,
                                    radius = 20.dp,
                                    tight = 6.dp,
                                    strength = 1.1f,
                                )
                                .clickable {
                                    if (entry.length < 4) {
                                        entry += key
                                        if (entry.length == 4) {
                                            val pin = entry
                                            entry = ""
                                            onSubmit(pin)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = key,
                                fontSize = 24.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Palette.Ink,
                            )
                        }
                    }
                }
            }
        }

        if (onBack != null) {
            Spacer(Modifier.height(24.dp))
            MonoButton("Cancel", onBack)
        }
    }
}

/**
 * Setting or changing the PIN.
 *
 * Two steps: choose, then confirm. The weak-PIN check runs before the confirm step so
 * the user is not asked to retype something that will be rejected anyway.
 */
@Composable
fun PinSetupScreen(
    isChanging: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    var step by remember { mutableStateOf(0) }
    var first by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }

    val title = when {
        isChanging -> "Change your PIN"
        step == 0 -> "Set a PIN"
        else -> "Confirm the PIN"
    }
    val subtitle = when {
        step == 0 -> "Four digits. Avoid 1234 and repeated digits."
        else -> "Enter the same four digits again."
    }

    LockScreen(
        title = title,
        subtitle = subtitle,
        error = when {
            mismatch -> "Those did not match. Start again."
            else -> error
        },
        onBack = {
            if (step == 1) {
                step = 0
                first = ""
                mismatch = false
            } else {
                onBack()
            }
        },
        onSubmit = { pin ->
            if (step == 0) {
                if (com.sarim.khata.security.AppLock.isWeakPin(pin)) {
                    // Rejected before the confirm step: no point asking twice for a PIN
                    // that will not be accepted.
                    onSubmit(pin)
                } else {
                    first = pin
                    step = 1
                    mismatch = false
                }
            } else {
                if (pin == first) {
                    onSubmit(pin)
                } else {
                    step = 0
                    first = ""
                    mismatch = true
                }
            }
        },
    )

    if (onRemove != null) {
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * The app-lock settings screen.
 *
 * This is what the Settings row opens. Without it the PIN could never be set, which is
 * why the lock existed in the code but was unreachable.
 */
@Composable
fun AppLockScreen(
    lockEnabled: Boolean,
    timeoutSeconds: Int,
    lockOnScreenOff: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSetPin: () -> Unit,
    onDisable: () -> Unit,
    onTimeoutChange: (Int) -> Unit,
    onScreenOffChange: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        com.sarim.khata.ui.components.ScreenHeader(
            title = "App lock",
            meta = if (lockEnabled) "ON · A PIN IS REQUIRED TO OPEN KHATA" else "OFF",
            actionLabel = "BACK",
            onAction = onBack,
        )

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .leafBlock(
                    if (lockEnabled) Palette.GaveWash else Palette.Accents[2],
                    if (lockEnabled) Palette.Gave else Palette.Faint,
                    strength = 1.5f,
                )
                .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
        ) {
            Text(
                text = if (lockEnabled) "Khata is protected" else "Khata is not protected",
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = Palette.Ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (lockEnabled) {
                    "Anyone opening the app has to enter your four-digit PIN first."
                } else {
                    "Anyone who picks up this phone can open Khata and read every balance. " +
                        "A four-digit PIN is enough to stop that."
                },
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Palette.Muted,
            )
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(16.dp))
            if (lockEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonoButton("Change PIN", onSetPin, filled = true)
                    MonoButton("Turn off", onDisable)
                }
            } else {
                MonoButton("Set a PIN", onSetPin, filled = true, modifier = Modifier.fillMaxWidth())
            }
        }

        if (lockEnabled) {
            MonoLabel(
                text = "LOCK AFTER",
                color = Palette.Muted,
                size = 8,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 6.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                com.sarim.khata.security.LockPolicy.options.forEach { (seconds, label) ->
                    val active = timeoutSeconds == seconds
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                            .clickable { onTimeoutChange(seconds) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Palette.Ink,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onScreenOffChange(!lockOnScreenOff) }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Lock when the screen turns off", fontSize = 15.sp, color = Palette.Ink)
                    Text(
                        "The strictest setting, and the one worth using",
                        fontSize = 12.sp,
                        color = Palette.Muted,
                    )
                }
                Box(
                    Modifier
                        .size(width = 44.dp, height = 24.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (lockOnScreenOff) Palette.Gave else Palette.Faint.copy(alpha = 0.45f))
                        .padding(horizontal = 3.dp),
                    contentAlignment = if (lockOnScreenOff) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Box(Modifier.size(18.dp).clip(RoundedCornerShape(9.dp)).background(Palette.Paper))
                }
            }
            Hairline(Modifier.padding(horizontal = 24.dp))
        }
    }
}
