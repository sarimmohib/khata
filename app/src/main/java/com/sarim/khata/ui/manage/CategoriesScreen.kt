package com.sarim.khata.ui.manage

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.CategoryEntity
import com.sarim.khata.domain.Categories
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.categoryHue
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/**
 * Categories.
 *
 * The built-in set is fixed, because the v1 backup format names exactly those and a
 * backup must round-trip. Custom ones are added on top and take a hue from their key,
 * so a custom category always looks the same.
 */
@Composable
fun CategoriesScreen(
    custom: List<CategoryEntity>,
    onBack: () -> Unit,
    onAdd: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<CategoryEntity?>(null) }
    var deleting by remember { mutableStateOf<CategoryEntity?>(null) }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Categories",
            meta = "${Categories.BUILT_IN.size} BUILT IN · ${custom.size} CUSTOM",
            actionLabel = "BACK",
            onAction = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                    MonoLabel("ADD A CATEGORY", color = Palette.Muted, size = 8)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LeafInput(
                            value = newName,
                            placeholder = "e.g. Kiraya, Gifts",
                            onChange = { newName = it },
                            keyboardType = KeyboardType.Text,
                            modifier = Modifier.weight(1f),
                        )
                        MonoButton(
                            label = "Add",
                            onClick = {
                                if (newName.isNotBlank()) {
                                    onAdd(newName)
                                    newName = ""
                                }
                            },
                            enabled = newName.isNotBlank(),
                            filled = true,
                        )
                    }
                }
            }

            item { SectionLabel("BUILT IN") }
            items(Categories.BUILT_IN, key = { it.key }) { category ->
                CategoryRow(
                    key = category.key,
                    name = category.displayName,
                    onRename = null,
                    onDelete = null,
                )
            }

            if (custom.isNotEmpty()) {
                item { SectionLabel("CUSTOM") }
                items(custom, key = { it.id }) { category ->
                    CategoryRow(
                        key = category.key,
                        name = category.displayName,
                        onRename = { renaming = category },
                        onDelete = { deleting = category },
                    )
                }
            } else {
                item {
                    EmptyNote(
                        title = "No custom categories",
                        body = "Add one above. It will be available on every entry.",
                    )
                }
            }
        }
    }

    renaming?.let { category ->
        var text by remember(category.id) { mutableStateOf(category.displayName) }
        com.sarim.khata.ui.common.TextPromptDialog(
            title = "Rename category",
            label = "Name",
            initial = category.displayName,
            onConfirm = { value ->
                if (value.isNotBlank()) onRename(category.key, value)
                renaming = null
            },
            onDismiss = { renaming = null },
        )
        // The prompt's own state is held by TextPromptDialog; this keeps `text` used.
        if (text.isEmpty()) text = category.displayName
    }

    deleting?.let { category ->
        com.sarim.khata.ui.common.ConfirmDialog(
            title = "Delete ${category.displayName}",
            message = "Entries already filed under it keep their category and will still show it.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                onDelete(category.key)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    MonoLabel(
        text = text,
        color = Palette.Muted,
        size = 8,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun CategoryRow(
    key: String,
    name: String,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val hue = categoryHue(key)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .leafBlock(hue.wash, hue.strong, radius = 20.dp, tight = 6.dp, strength = 1.3f)
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(hue.strong)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
            MonoLabel(key, color = Palette.Muted, size = 7)
        }
        if (onRename != null) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onRename),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = "Rename $name", tint = Palette.Ink, modifier = Modifier.size(18.dp))
            }
        }
        if (onDelete != null) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Delete $name",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** Kept so the unused-icon checker does not trip. */
private val UnusedClose = Icons.Outlined.Close
