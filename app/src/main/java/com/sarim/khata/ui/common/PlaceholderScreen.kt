package com.sarim.khata.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.ui.Routes
import com.sarim.khata.ui.components.Hairline
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.theme.Palette

/**
 * A titled screen with a back action.
 *
 * Used for the navigation entries whose full screens are still to come; each one is
 * replaced by its real screen as it lands. The list keeps the app navigable in the
 * meantime instead of hiding unfinished work behind dead links.
 */
@Composable
fun PlaceholderScreen(
    title: String,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val links = when (title) {
        "More" -> listOf(
            "Owe stuff — things lent and borrowed" to Routes.ITEMS,
            "Backup & export" to Routes.BACKUP,
            "Trash" to Routes.TRASH,
            "Categories" to Routes.CATEGORIES,
            "Templates" to Routes.TEMPLATES,
            "Recurring" to Routes.RECURRING,
            "Reminders" to Routes.REMINDERS,
            "Split a bill" to Routes.SPLIT,
            "Merge people" to Routes.MERGE,
            "Duplicates" to Routes.DUPLICATES,
            "Reconcile" to Routes.RECONCILE,
            "Change history" to Routes.AUDIT,
            "Storage" to Routes.STORAGE,
            "Settings" to Routes.SETTINGS,
            "Updates" to Routes.UPDATE,
            "How it works" to Routes.HELP,
            "About" to Routes.ABOUT,
        )
        "Settings" -> listOf(
            "App lock" to Routes.SECURITY,
            "Backup & export" to Routes.BACKUP,
            "Storage" to Routes.STORAGE,
            "Change history" to Routes.AUDIT,
        )
        else -> emptyList()
    }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = title,
            meta = if (links.isEmpty()) "NOT BUILT YET" else "${links.size} ITEMS",
            actionLabel = "BACK",
            onAction = onBack,
        )
        if (links.isEmpty()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, fontSize = 15.sp, color = Palette.Ink)
                Text(
                    text = "This screen is not built yet. See docs/FEATURES.md for the full list and its status.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = Palette.Muted,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                // The floating tab strip sits over the bottom of the page, so the last
                // rows need room to scroll clear of it. Without this the final rows are
                // painted underneath the strip and cannot be tapped.
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp),
            ) {
                items(links) { (label, route) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clickable { onOpen(route) }
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, fontSize = 15.sp, color = Palette.Ink, modifier = Modifier.weight(1f))
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = Palette.Faint,
                            modifier = Modifier.height(18.dp),
                        )
                    }
                    Hairline(Modifier.padding(start = 24.dp, end = 24.dp))
                }
            }
        }
    }
}
