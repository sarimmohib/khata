package com.sarim.khata.ui.backup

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.sarim.khata.backup.ImportMode
import com.sarim.khata.domain.Money
import com.sarim.khata.ui.ImportState
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.KhataSnackbarHost
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/**
 * Import and export.
 *
 * Import always shows a preview first: how many people and entries the file holds,
 * how many of those already exist, and — for a v1 file — how many `payments` will
 * become real entries in the opposite direction.
 */
@Composable
fun BackupScreen(
    state: ImportState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onReadUri: (android.net.Uri) -> Unit,
    onSetMode: (ImportMode) -> Unit,
    onCommit: () -> Unit,
    onClear: () -> Unit,
    onExportV1: ((String, String) -> Unit) -> Unit,
    onExportV2: ((String, String) -> Unit) -> Unit,
    onExportCsv: ((String, String) -> Unit) -> Unit,
    onWriteToUri: (android.net.Uri, String) -> Unit,
) {
    var pendingExport by remember { mutableStateOf<Pair<String, String>?>(null) }

    val openPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onReadUri)
    }
    val savePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val pending = pendingExport
        if (uri != null && pending != null) {
            onWriteToUri(uri, pending.second)
        }
        pendingExport = null
    }

    Box(Modifier.fillMaxSize().background(Palette.Bone)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Backup",
                meta = "IMPORT · EXPORT",
                actionLabel = "BACK",
                onAction = onBack,
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                item {
                    LeafPanel(
                        spine = Palette.Teal,
                        meta = "IMPORT",
                    ) {
                        Text(
                            "Reads the khata backup JSON, including files written by the older app. " +
                                "A file that stored repayments in a `payments` list gets one new " +
                                "\"I took\" or \"I gave\" entry per payment, so the balance stays the same.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Palette.Muted,
                        )
                        Spacer(Modifier.height(14.dp))
                        MonoButton(
                            label = "Choose a file",
                            onClick = {
                                openPicker.launch(
                                    arrayOf("application/json", "text/csv", "text/*", "*/*")
                                )
                            },
                            enabled = !state.isBusy,
                            filled = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                state.error?.let { error ->
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .leafBlock(
                                    MaterialTheme.colorScheme.errorContainer,
                                    MaterialTheme.colorScheme.error,
                                    radius = 20.dp,
                                    tight = 6.dp,
                                    strength = 1.8f,
                                )
                                .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.height(18.dp),
                            )
                            Spacer(Modifier.height(0.dp))
                            Text(
                                text = "  $error",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                state.preview?.let { preview ->
                    item {
                        LeafPanel(spine = Palette.Violet, meta = preview.fileName.uppercase()) {
                            KeyValue("Format", if (preview.version == 0) "CSV" else "JSON v${preview.version}")
                            KeyValue("People", preview.peopleCount.toString())
                            KeyValue("Entries", preview.entryCount.toString())
                            if (preview.convertedPayments > 0) {
                                KeyValue("Payments becoming entries", preview.convertedPayments.toString())
                            }
                            KeyValue(
                                "Net balance",
                                "Rs ${Money.toGrouped(kotlin.math.abs(preview.netBalance))} " +
                                    if (preview.netBalance > 0L) "(they owe you)"
                                    else if (preview.netBalance < 0L) "(you owe)"
                                    else "(settled)",
                            )
                            if (preview.duplicateEntryCount > 0) {
                                KeyValue("Already in your book", "${preview.duplicateEntryCount} entries")
                            }

                            if (preview.perPerson.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                MonoLabel("PER PERSON", color = Palette.Muted, size = 8)
                                Spacer(Modifier.height(4.dp))
                                preview.perPerson.forEach { (name, count, net) ->
                                    KeyValue(name, "$count · ${Money.toCompact(kotlin.math.abs(net))}")
                                }
                            }

                            if (preview.warnings.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                MonoLabel("NOTES", color = Palette.Muted, size = 8)
                                Spacer(Modifier.height(4.dp))
                                preview.warnings.take(8).forEach { warning ->
                                    Text(
                                        "• $warning",
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = Palette.Muted,
                                    )
                                }
                            }
                            if (preview.errors.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                preview.errors.forEach { error ->
                                    Text(
                                        "• $error",
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            MonoLabel("HOW TO IMPORT", color = Palette.Muted, size = 8)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip("Merge", state.mode == ImportMode.MERGE) { onSetMode(ImportMode.MERGE) }
                                Chip("Replace everything", state.mode == ImportMode.REPLACE) {
                                    onSetMode(ImportMode.REPLACE)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (state.mode == ImportMode.MERGE) {
                                    "Keeps what you already have and skips duplicates."
                                } else {
                                    "Deletes everything in the app first. A backup is taken before this runs."
                                },
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = Palette.Muted,
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MonoButton("Cancel", onClear, modifier = Modifier.weight(1f))
                                MonoButton(
                                    label = "Import",
                                    onClick = onCommit,
                                    enabled = preview.errors.isEmpty() && !state.isBusy,
                                    filled = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                state.report?.let { report ->
                    item {
                        LeafPanel(spine = Palette.Gave, meta = "IMPORT FINISHED") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Palette.Gave,
                                    modifier = Modifier.height(18.dp),
                                )
                                Text(
                                    "  ${report.entriesAdded} entries added",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Palette.Ink,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            KeyValue("People added", report.peopleAdded.toString())
                            if (report.entriesSkipped > 0) {
                                KeyValue("Skipped (already present)", report.entriesSkipped.toString())
                            }
                            if (report.convertedPayments > 0) {
                                KeyValue("Payments converted", report.convertedPayments.toString())
                            }
                            Spacer(Modifier.height(12.dp))
                            MonoButton("Done", onClear, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                item {
                    LeafPanel(spine = Palette.Faint, meta = "EXPORT") {
                        Text(
                            "The v1 JSON is the same format the older app reads, so you are never locked in.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Palette.Muted,
                        )
                        Spacer(Modifier.height(14.dp))
                        ExportButton("Backup (v1 JSON, compatible)") {
                            onExportV1 { name, text ->
                                pendingExport = name to text
                                savePicker.launch(name)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        ExportButton("Full backup (v2 JSON)") {
                            onExportV2 { name, text ->
                                pendingExport = name to text
                                savePicker.launch(name)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        ExportButton("Spreadsheet (CSV)") {
                            onExportCsv { name, text ->
                                pendingExport = name to text
                                savePicker.launch(name)
                            }
                        }
                    }
                }
            }
        }

        KhataSnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun LeafPanel(
    spine: androidx.compose.ui.graphics.Color,
    meta: String,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .leafBlock(
                tint = MaterialTheme.colorScheme.primaryContainer,
                spine = spine,
                radius = 24.dp,
                tight = 6.dp,
                strength = 1.6f,
            )
            .padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 18.dp),
    ) {
        MonoLabel(meta, color = Palette.Muted, size = 8)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun ExportButton(label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Download,
            contentDescription = null,
            tint = Palette.Ink,
            modifier = Modifier.height(18.dp),
        )
        Text("  $label", fontSize = 14.sp, color = Palette.Ink)
    }
}


@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHighest
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Palette.Ink,
        )
    }
}

@Composable
private fun KeyValue(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 12.sp, color = Palette.Muted)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
    }
}
