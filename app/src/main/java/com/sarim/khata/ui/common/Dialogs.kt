package com.sarim.khata.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.theme.Palette

/**
 * A confirmation, drawn as a sheet-like card rather than a Material dialog so it
 * belongs to the same look as the rest of the app.
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    dismissLabel: String = "Cancel",
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(24.dp),
        ) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            Text(message, fontSize = 14.sp, lineHeight = 20.sp, color = Palette.Muted)
            androidx.compose.foundation.layout.Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonoButton(dismissLabel, onDismiss, modifier = Modifier.weight(1f))
                MonoButton(
                    confirmLabel,
                    onConfirm,
                    filled = !destructive,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * A destructive confirmation that requires typing a word, so a wipe cannot happen
 * by a stray tap.
 */
@Composable
fun TypeToConfirmDialog(
    title: String,
    message: String,
    word: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    val matches = typed.trim().equals(word, ignoreCase = true)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            Text(message, fontSize = 14.sp, lineHeight = 20.sp, color = Palette.Muted)
            androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
            Text("Type \"$word\" to confirm.", fontSize = 12.sp, color = Palette.Muted)
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                singleLine = true,
                label = { Text(word) },
                modifier = Modifier.fillMaxWidth(),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
                MonoButton(
                    confirmLabel,
                    onConfirm,
                    enabled = matches,
                    filled = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** A single-field text prompt, used for names, tags and template names. */
@Composable
fun TextPromptDialog(
    title: String,
    label: String,
    initial: String = "",
    confirmLabel: String = "Save",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    allowBlank: Boolean = false,
) {
    var text by remember { mutableStateOf(initial) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(24.dp),
        ) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
            androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(label) },
                modifier = Modifier.fillMaxWidth(),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
                MonoButton(
                    confirmLabel,
                    { onConfirm(text.trim()) },
                    enabled = allowBlank || text.isNotBlank(),
                    filled = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** A dismissible inline banner for warnings and errors. */
@Composable
fun Banner(
    message: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onDismiss: (() -> Unit)? = null,
) {
    val container = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(container)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isError) {
            Icon(Icons.Outlined.Warning, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        }
        Text(
            text = message,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = content,
            modifier = Modifier.weight(1f),
        )
        if (onDismiss != null) {
            Text(
                text = "Dismiss",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = content,
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 6.dp),
            )
        }
    }
}
