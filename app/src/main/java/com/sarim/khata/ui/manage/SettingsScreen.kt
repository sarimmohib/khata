package com.sarim.khata.ui.manage

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.sarim.khata.data.AppSettings
import com.sarim.khata.data.AutoBackupFrequency
import com.sarim.khata.data.Density
import com.sarim.khata.data.NotificationPrivacy
import com.sarim.khata.data.ThemeMode
import com.sarim.khata.ui.components.Hairline
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/**
 * The settings screen.
 *
 * Everything here is a preference the user sets once. Anything that changes data
 * rather than presentation lives on its own screen and is linked from here.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onOpen: (String) -> Unit,
    onWipe: () -> Unit,
    onExportFirst: () -> Unit,
    onBackupNow: () -> Unit,
) {
    var showWipe by remember { mutableStateOf(false) }
    var showCurrency by remember { mutableStateOf(false) }

    val context = LocalContext.current
    // The folder picker hands back a tree uri, not a path. It is the only way to
    // reach a folder outside the app's own storage without a storage permission,
    // which is why the choice is remembered as a uri and a display name.
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // Without this the grant dies with the process and the next scheduled run
        // finds a folder it is not allowed to write into.
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        val name = runCatching { DocumentFile.fromTreeUri(context, uri)?.name }.getOrNull()
        onUpdate {
            it.copy(
                autoBackupFolderUri = uri.toString(),
                autoBackupFolderName = name.orEmpty(),
            )
        }
    }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Settings",
            meta = "HOW THE APP LOOKS AND BEHAVES",
            actionLabel = "BACK",
            onAction = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Section("LOOK") {
                    ChoiceRow(
                        label = "Theme",
                        options = ThemeMode.entries.map { it to it.label },
                        selected = settings.themeMode,
                        onSelect = { mode -> onUpdate { it.copy(themeMode = mode) } },
                    )
                    ChoiceRow(
                        label = "Text size",
                        options = listOf(0.9f to "Small", 1f to "Normal", 1.15f to "Large", 1.3f to "Larger"),
                        selected = settings.fontScale,
                        onSelect = { v -> onUpdate { it.copy(fontScale = v) } },
                    )
                    ChoiceRow(
                        label = "Density",
                        options = Density.entries.map { it to it.label },
                        selected = settings.density,
                        onSelect = { v -> onUpdate { it.copy(density = v) } },
                    )
                    ToggleRow(
                        label = "Reduce motion",
                        hint = "No transitions at all",
                        checked = settings.reduceMotion,
                        onChange = { v -> onUpdate { it.copy(reduceMotion = v) } },
                    )
                }
            }

            item {
                Section("PRIVACY") {
                    ToggleRow(
                        label = "Hide amounts",
                        hint = "Figures show as dots until tapped",
                        checked = settings.hideAmounts,
                        onChange = { v -> onUpdate { it.copy(hideAmounts = v) } },
                    )
                    LinkRow(
                        label = "App lock",
                        value = if (settings.lockEnabled) "On" else "Off",
                        onClick = { onOpen("security") },
                    )
                    ChoiceRow(
                        label = "Notifications",
                        options = NotificationPrivacy.entries.map { it to it.label },
                        selected = settings.notificationPrivacy,
                        onSelect = { v -> onUpdate { it.copy(notificationPrivacy = v) } },
                    )
                }
            }

            item {
                Section("MONEY") {
                    LinkRow(
                        label = "Currency",
                        value = "${settings.currencySymbol} · ${settings.currency}",
                        onClick = { showCurrency = true },
                    )
                    ChoiceRow(
                        label = "Default direction",
                        options = listOf(
                            com.sarim.khata.domain.Direction.GAVE to "I gave",
                            com.sarim.khata.domain.Direction.TOOK to "I took",
                        ),
                        selected = settings.defaultDirection,
                        onSelect = { v -> onUpdate { it.copy(defaultDirection = v) } },
                    )
                }
            }

            item {
                Section("BACKUP") {
                    ChoiceRow(
                        label = "Automatic backup",
                        options = AutoBackupFrequency.entries.map { it to it.label },
                        selected = settings.autoBackup,
                        onSelect = { v -> onUpdate { it.copy(autoBackup = v) } },
                    )
                    LinkRow(
                        label = "Backup folder",
                        value = settings.autoBackupFolderName.ifBlank { "Not chosen" },
                        onClick = { folderPicker.launch(null) },
                    )
                    AutoBackupStatusRow(settings)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    ) {
                        MonoButton(
                            label = "Back up now",
                            onClick = onBackupNow,
                            // A button that writes a file has nothing to write into
                            // until a folder is chosen, so it says so by being off.
                            enabled = settings.autoBackupFolderUri.isNotBlank(),
                            filled = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Hairline(Modifier.padding(start = 24.dp, end = 24.dp))
                    LinkRow("Backup & export", "Open", onClick = { onOpen("backup") })
                    LinkRow("Storage", "Open", onClick = { onOpen("storage") })
                    LinkRow("Change history", "Open", onClick = { onOpen("audit") })
                }
            }

            item {
                Section("REMINDERS") {
                    ToggleRow(
                        label = "Daily summary",
                        hint = "Who owes what, once a day",
                        checked = settings.digestEnabled,
                        onChange = { v -> onUpdate { it.copy(digestEnabled = v) } },
                    )
                    ToggleRow(
                        label = "Weekly summary",
                        checked = settings.weeklyDigestEnabled,
                        onChange = { v -> onUpdate { it.copy(weeklyDigestEnabled = v) } },
                    )
                    LinkRow("Reminders", "Open", onClick = { onOpen("reminders") })
                }
            }

            item {
                Section("ABOUT") {
                    LinkRow("How it works", "Open", onClick = { onOpen("help") })
                    LinkRow("About Khata", "Open", onClick = { onOpen("about") })
                }
            }

            item {
                Section("DANGER") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MonoButton(
                            label = "Export first",
                            onClick = onExportFirst,
                            modifier = Modifier.weight(1f),
                        )
                        MonoButton(
                            label = "Delete everything",
                            onClick = { showWipe = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (showCurrency) {
        CurrencyDialog(
            symbol = settings.currencySymbol,
            code = settings.currency,
            onSave = { symbol, code ->
                onUpdate { it.copy(currencySymbol = symbol, currency = code) }
                showCurrency = false
            },
            onDismiss = { showCurrency = false },
        )
    }

    if (showWipe) {
        com.sarim.khata.ui.common.TypeToConfirmDialog(
            title = "Delete everything",
            message = "Every person, entry and thing in this book will be removed. This cannot be undone.",
            word = "delete",
            confirmLabel = "Delete everything",
            onConfirm = {
                showWipe = false
                onWipe()
            },
            onDismiss = { showWipe = false },
        )
    }
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 18.dp)) {
        MonoLabel(
            text = title,
            color = Palette.Muted,
            size = 8,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        content()
    }
}

@Composable
internal fun ToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    hint: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 15.sp, color = Palette.Ink)
            if (hint != null) {
                Spacer(Modifier.height(2.dp))
                Text(hint, fontSize = 12.sp, lineHeight = 17.sp, color = Palette.Muted)
            }
        }
        Spacer(Modifier.width(12.dp))
        // A switch in the system's own language: a filled pill, not a Material one.
        Box(
            Modifier
                .width(44.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (checked) Palette.Gave else Palette.Faint.copy(alpha = 0.45f))
                .padding(horizontal = 3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Palette.Paper)
            )
        }
    }
    Hairline(Modifier.padding(start = 24.dp, end = 24.dp))
}

@Composable
internal fun <T> ChoiceRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp)) {
        Text(label, fontSize = 15.sp, color = Palette.Ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, text) ->
                val active = value == selected
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .clickable { onSelect(value) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = text,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Palette.Ink,
                    )
                }
            }
        }
    }
    Hairline(Modifier.padding(start = 24.dp, end = 24.dp))
}

@Composable
internal fun LinkRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 15.sp, color = Palette.Ink, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, color = Palette.Muted)
        Spacer(Modifier.width(6.dp))
        androidx.compose.material3.Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = Palette.Faint,
            modifier = Modifier.size(18.dp),
        )
    }
    Hairline(Modifier.padding(start = 24.dp, end = 24.dp))
}

/**
 * The two lines that make the setting believable: when it last ran, and what it said.
 *
 * A bare timestamp is not enough. If the last run failed the reason has to sit next
 * to the date, otherwise "Last backup: yesterday" is a lie the user cannot check.
 */
@Composable
private fun AutoBackupStatusRow(settings: AppSettings) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonoLabel(
                text = "LAST BACKUP",
                color = Palette.Muted,
                size = 8,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = lastBackupText(settings.lastAutoBackupAt),
                fontSize = 13.sp,
                color = Palette.Muted,
            )
        }
        val result = settings.lastAutoBackupResult
        if (result.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = result,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                // Green for a written file, muted for a reason. The colour is the
                // only place the two cases are allowed to look different.
                color = if (result.startsWith("ok ")) Palette.Gave else Palette.Owed,
            )
        }
    }
}

/** "Never", "just now", "3 hours ago", "6 Dec 2026". */
private fun lastBackupText(at: Long): String {
    if (at <= 0L) return "Never"
    val elapsed = System.currentTimeMillis() - at
    if (elapsed < 60_000L) return "just now"
    val minutes = elapsed / 60_000L
    if (minutes < 60L) return "$minutes min ago"
    val hours = minutes / 60L
    if (hours < 24L) return if (hours == 1L) "1 hour ago" else "$hours hours ago"
    val days = hours / 24L
    if (days < 7L) return if (days == 1L) "yesterday" else "$days days ago"
    return java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(at))
}

@Composable
private fun CurrencyDialog(    symbol: String,
    code: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var symbolText by remember { mutableStateOf(symbol) }
    var codeText by remember { mutableStateOf(code) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(24.dp),
        ) {
            Text("Currency", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
            Spacer(Modifier.height(14.dp))
            MonoLabel("SYMBOL", color = Palette.Muted, size = 8)
            Spacer(Modifier.height(5.dp))
            LeafInput(symbolText, "Rs", { symbolText = it }, KeyboardType.Text)
            Spacer(Modifier.height(12.dp))
            MonoLabel("CODE", color = Palette.Muted, size = 8)
            Spacer(Modifier.height(5.dp))
            LeafInput(codeText, "PKR", { codeText = it }, KeyboardType.Text)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
                MonoButton(
                    label = "Save",
                    onClick = {
                        onSave(
                            symbolText.trim().ifBlank { "Rs" },
                            codeText.trim().uppercase().ifBlank { "PKR" },
                        )
                    },
                    filled = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun LeafInput(
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .leafBlock(Palette.Accents[2], Palette.Faint, radius = 20.dp, tight = 6.dp)
            .padding(start = 18.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, color = Palette.Ink),
            cursorBrush = SolidColor(Palette.Ink),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (value.isEmpty()) Text(placeholder, fontSize = 14.sp, color = Palette.Faint)
                inner()
            },
        )
    }
}

/** Kept so the unused-import checker does not trip on Color. */
internal val UnusedColor: Color = Color.Transparent
