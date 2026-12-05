package com.sarim.khata.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.domain.Money
import com.sarim.khata.ui.ImportState
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.components.spineFor
import com.sarim.khata.ui.theme.Palette

/**
 * First run.
 *
 * Three pages: what the two directions mean, how a repayment works, and getting
 * data in. The import button is on the last page so an existing book can be
 * restored before anything else happens.
 */
@Composable
fun OnboardingScreen(
    importState: ImportState,
    onReadUri: (android.net.Uri) -> Unit,
    onCommitImport: () -> Unit,
    onClearImport: () -> Unit,
    onFinish: () -> Unit,
    onCreateSample: () -> Unit,
) {
    var page by remember { mutableIntStateOf(0) }
    val openPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onReadUri)
    }

    Box(Modifier.fillMaxSize().background(Palette.Bone)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoLabel("KHATA", color = Palette.Muted, size = 9)
                Text(
                    text = "Skip",
                    fontSize = 14.sp,
                    color = Palette.Muted,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clickable(onClick = onFinish)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                )
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                when (page) {
                    0 -> DirectionsPage()
                    1 -> RepaymentPage()
                    else -> ImportPage(
                        importState = importState,
                        onPickFile = {
                            openPicker.launch(arrayOf("application/json", "text/csv", "text/*", "*/*"))
                        },
                        onCommit = onCommitImport,
                        onClear = onClearImport,
                        onCreateSample = onCreateSample,
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                repeat(3) { index ->
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (index == page) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == page) Palette.Ink else Palette.Faint.copy(alpha = 0.4f)
                            )
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (page > 0) {
                    MonoButton("Back", { page-- }, modifier = Modifier.weight(1f))
                }
                MonoButton(
                    label = if (page < 2) "Next" else "Start using Khata",
                    onClick = { if (page < 2) page++ else onFinish() },
                    filled = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DirectionsPage() {
    Column {
        Text(
            "Two ways money moves",
            fontSize = 28.sp,
            lineHeight = 34.sp,
            color = Palette.Ink,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Every entry is one of two things. That is the whole app.",
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = Palette.Muted,
        )
        Spacer(Modifier.height(28.dp))
        DirectionCard(
            title = "I gave",
            body = "You handed them money. They now owe you.",
            tint = Palette.GaveWash,
            spine = Palette.Gave,
            gave = true,
        )
        Spacer(Modifier.height(12.dp))
        DirectionCard(
            title = "I took",
            body = "You received money from them. You now owe them.",
            tint = Palette.OwedWash,
            spine = Palette.Owed,
            gave = false,
        )
    }
}

@Composable
private fun DirectionCard(
    title: String,
    body: String,
    tint: Color,
    spine: Color,
    gave: Boolean,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .leafBlock(tint, spine, radius = 24.dp, tight = 6.dp, strength = 1.6f)
            .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (gave) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
            contentDescription = null,
            tint = spine,
            modifier = Modifier.size(28.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = spine)
            Spacer(Modifier.height(3.dp))
            Text(body, fontSize = 14.sp, lineHeight = 20.sp, color = Palette.Ink)
        }
    }
}

@Composable
private fun RepaymentPage() {
    Column {
        Text(
            "Repaying is just another entry",
            fontSize = 28.sp,
            lineHeight = 34.sp,
            color = Palette.Ink,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Nothing is ever marked \"paid\". A repayment is a new entry in the other direction, and the balance takes care of itself.",
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = Palette.Muted,
        )
        Spacer(Modifier.height(28.dp))

        // The worked example, laid out as the page it describes.
        Column(
            Modifier
                .fillMaxWidth()
                .leafBlock(MaterialTheme.colorScheme.primaryContainer, Palette.Faint, radius = 24.dp, tight = 6.dp, strength = 1.6f)
                .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
        ) {
            ExampleLine("You give Ali", "I GAVE", "300.00", Palette.Gave)
            Spacer(Modifier.height(12.dp))
            ExampleLine("Ali pays you back", "I TOOK", "300.00", Palette.Owed)
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Palette.Faint.copy(alpha = 0.4f))
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoLabel("BALANCE", color = Palette.Muted, size = 8)
                Text("Settled", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Palette.Settled)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Give 300, they owe 300. Add 300 as \"I took\", the balance is zero.",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = Palette.Muted,
        )
    }
}

@Composable
private fun ExampleLine(label: String, status: String, amount: String, tint: Color) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(label, fontSize = 14.sp, color = Palette.Ink)
            Spacer(Modifier.height(2.dp))
            MonoLabel(status, color = tint, size = 8)
        }
        Text(
            text = "Rs $amount",
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
        )
    }
}

@Composable
private fun ImportPage(
    importState: ImportState,
    onPickFile: () -> Unit,
    onCommit: () -> Unit,
    onClear: () -> Unit,
    onCreateSample: () -> Unit,
) {
    Column {
        Text(
            "Bring your book",
            fontSize = 28.sp,
            lineHeight = 34.sp,
            color = Palette.Ink,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Restore a backup from the older app, or start empty.",
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = Palette.Muted,
        )
        Spacer(Modifier.height(28.dp))

        val preview = importState.preview
        val report = importState.report
        when {
            report != null -> {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .leafBlock(
                            MaterialTheme.colorScheme.primaryContainer,
                            Palette.Gave,
                            radius = 24.dp,
                            tight = 6.dp,
                            strength = 1.8f,
                        )
                        .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
                ) {
                    Text("Imported", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${report.peopleAdded} people, ${report.entriesAdded} entries",
                        fontSize = 14.sp,
                        color = Palette.Ink,
                    )
                    if (report.convertedPayments > 0) {
                        Spacer(Modifier.height(4.dp))
                        MonoLabel(
                            "${report.convertedPayments} REPAYMENTS BECAME ENTRIES",
                            color = Palette.Muted,
                            size = 8,
                        )
                    }
                }
            }
            preview != null -> {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .leafBlock(
                            MaterialTheme.colorScheme.primaryContainer,
                            Palette.Teal,
                            radius = 24.dp,
                            tight = 6.dp,
                            strength = 1.6f,
                        )
                        .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
                ) {
                    Text(preview.fileName, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${preview.peopleCount} people · ${preview.entryCount} entries",
                        fontSize = 14.sp,
                        color = Palette.Ink,
                    )
                    if (preview.convertedPayments > 0) {
                        Spacer(Modifier.height(4.dp))
                        MonoLabel(
                            "${preview.convertedPayments} REPAYMENTS WILL BECOME ENTRIES",
                            color = Palette.Muted,
                            size = 8,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    MonoLabel(
                        "NET Rs ${Money.toGrouped(kotlin.math.abs(preview.netBalance))}",
                        color = Palette.Muted,
                        size = 8,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MonoButton("Cancel", onClear, modifier = Modifier.weight(1f))
                        MonoButton(
                            label = "Import",
                            onClick = onCommit,
                            enabled = preview.errors.isEmpty() && !importState.isBusy,
                            filled = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            else -> {
                MonoButton(
                    label = "Choose a backup file",
                    onClick = onPickFile,
                    enabled = !importState.isBusy,
                    filled = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                importState.error?.let { error ->
                    Spacer(Modifier.height(10.dp))
                    Text(error, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Or start with sample data",
                    fontSize = 14.sp,
                    color = Palette.Muted,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clickable(onClick = onCreateSample)
                        .padding(vertical = 12.dp),
                )
            }
        }
    }
}
