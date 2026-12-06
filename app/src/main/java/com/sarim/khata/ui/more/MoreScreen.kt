package com.sarim.khata.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.BuildConfig
import com.sarim.khata.ui.Routes
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Hues
import com.sarim.khata.ui.theme.Palette

/**
 * One row in More.
 *
 * [hue] gives each group its own colour, so the list is scannable by shape rather than
 * by reading every label.
 */
private data class MoreEntry(
    val label: String,
    val detail: String,
    val route: String,
    val hue: Float,
)

/**
 * The More tab.
 *
 * Grouped by what the thing is for, not by when it was built: what you track, what you
 * keep, what the app does to itself. Each row says what it holds, so the screen answers
 * "where do I find X" without being opened twice.
 */
@Composable
fun MoreScreen(
    personCount: Int,
    entryCount: Int,
    itemCount: Int,
    templateCount: Int,
    recurringCount: Int,
    reminderCount: Int,
    trashCount: Int,
    onOpen: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "More",
            meta = "$entryCount ENTRIES · $personCount PEOPLE · VERSION ${BuildConfig.VERSION_NAME}",
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            // The floating tab strip sits over the bottom of the page.
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item { GroupLabel("WHAT YOU TRACK") }
            item {
                MoreRow(
                    label = "Owe stuff",
                    detail = if (itemCount == 0) "Things lent and borrowed" else "$itemCount things out",
                    hue = Hues.TEAL,
                    onClick = { onOpen(Routes.ITEMS) },
                )
            }
            item {
                MoreRow(
                    label = "Categories",
                    detail = "What entries get filed under",
                    hue = Hues.ORANGE,
                    onClick = { onOpen(Routes.CATEGORIES) },
                )
            }
            item {
                MoreRow(
                    label = "Templates",
                    detail = if (templateCount == 0) "Save an entry to reuse it" else "$templateCount saved",
                    hue = Hues.VIOLET,
                    onClick = { onOpen(Routes.TEMPLATES) },
                )
            }
            item {
                MoreRow(
                    label = "Recurring",
                    detail = if (recurringCount == 0) "Rent, loans, anything repeating" else "$recurringCount rules",
                    hue = Hues.BLUE,
                    onClick = { onOpen(Routes.RECURRING) },
                )
            }
            item {
                MoreRow(
                    label = "Reminders",
                    detail = if (reminderCount == 0) "Be nudged about a balance" else "$reminderCount set",
                    hue = Hues.ROSE,
                    onClick = { onOpen(Routes.REMINDERS) },
                )
            }
            item {
                MoreRow(
                    label = "Split a bill",
                    detail = "Share one cost between several people",
                    hue = Hues.CYAN,
                    onClick = { onOpen(Routes.SPLIT) },
                )
            }

            item { GroupLabel("FIND AND FIX") }
            item {
                MoreRow(
                    label = "Search",
                    detail = "Look through every entry at once",
                    hue = Hues.INDIGO,
                    onClick = { onOpen(Routes.SEARCH) },
                )
            }
            item {
                MoreRow(
                    label = "Reports",
                    detail = "Summaries you can export",
                    hue = Hues.GOLD,
                    onClick = { onOpen(Routes.REPORT) },
                )
            }
            item {
                MoreRow(
                    label = "Duplicates",
                    detail = "Entries that look the same",
                    hue = Hues.MAGENTA,
                    onClick = { onOpen(Routes.DUPLICATES) },
                )
            }
            item {
                MoreRow(
                    label = "Merge people",
                    detail = "Two names for one person",
                    hue = Hues.LEAF,
                    onClick = { onOpen(Routes.MERGE) },
                )
            }
            item {
                MoreRow(
                    label = "Reconcile",
                    detail = "Check each balance against what you expect",
                    hue = Hues.GREEN,
                    onClick = { onOpen(Routes.RECONCILE) },
                )
            }

            item { GroupLabel("WHAT THE APP KEEPS") }
            item {
                MoreRow(
                    label = "Backup & export",
                    detail = "Import, export, automatic backups",
                    hue = Hues.TEAL,
                    onClick = { onOpen(Routes.BACKUP) },
                )
            }
            item {
                MoreRow(
                    label = "Trash",
                    detail = if (trashCount == 0) "Nothing deleted" else "$trashCount recoverable",
                    hue = Hues.RED,
                    onClick = { onOpen(Routes.TRASH) },
                )
            }
            item {
                MoreRow(
                    label = "Change history",
                    detail = "Every change, in order",
                    hue = Hues.VIOLET,
                    onClick = { onOpen(Routes.AUDIT) },
                )
            }
            item {
                MoreRow(
                    label = "Storage",
                    detail = "What is on this device",
                    hue = Hues.BLUE,
                    onClick = { onOpen(Routes.STORAGE) },
                )
            }

            item { GroupLabel("THE APP") }
            item {
                MoreRow(
                    label = "Settings",
                    detail = "Look, privacy, money, backup",
                    hue = Hues.CYAN,
                    onClick = { onOpen(Routes.SETTINGS) },
                )
            }
            item {
                MoreRow(
                    label = "App lock",
                    detail = "Require a PIN to open Khata",
                    hue = Hues.RED,
                    onClick = { onOpen(Routes.SECURITY) },
                )
            }
            item {
                MoreRow(
                    label = "Updates",
                    detail = "You are on ${BuildConfig.VERSION_NAME}",
                    hue = Hues.GOLD,
                    onClick = { onOpen(Routes.UPDATE) },
                )
            }
            item {
                MoreRow(
                    label = "How it works",
                    detail = "The whole model on one page",
                    hue = Hues.LEAF,
                    onClick = { onOpen(Routes.HELP) },
                )
            }
            item {
                MoreRow(
                    label = "About",
                    detail = "Version, licence, what it does not do",
                    hue = Hues.INDIGO,
                    onClick = { onOpen(Routes.ABOUT) },
                )
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    MonoLabel(
        text = text,
        color = Palette.Muted,
        size = 8,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun MoreRow(
    label: String,
    detail: String,
    hue: Float,
    onClick: () -> Unit,
) {
    val tone = com.sarim.khata.ui.theme.Hues.of(hue, Palette.isDark)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .leafBlock(tone.wash, tone.strong, radius = 20.dp, tight = 6.dp, strength = 1.2f)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Palette.Ink,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = detail,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = Palette.Muted,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = tone.strong,
            modifier = Modifier.size(18.dp),
        )
    }
}

