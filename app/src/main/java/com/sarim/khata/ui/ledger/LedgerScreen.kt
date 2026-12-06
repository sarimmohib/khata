package com.sarim.khata.ui.ledger

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.AppSettings
import com.sarim.khata.data.Json
import com.sarim.khata.data.LedgerRow
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryFilter
import com.sarim.khata.domain.EntryGroup
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.EntrySort
import com.sarim.khata.domain.Money
import com.sarim.khata.ui.LedgerState
import com.sarim.khata.ui.components.AmountColumn
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.Hairline
import com.sarim.khata.ui.components.IconAction
import com.sarim.khata.ui.components.InkSheet
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.SheetAction
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.components.spineFor
import com.sarim.khata.ui.theme.Palette
import com.sarim.khata.ui.toLedger

/**
 * Every entry in the book, with filters.
 *
 * This is the auditing view: it shows the same rows the person screens show, so a
 * settlement is visible as its own entry rather than as a flag on an old one.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun LedgerScreen(
    state: LedgerState,
    settings: AppSettings,
    snackbarHostState: SnackbarHostState,
    peopleNames: Map<String, String>,
    onUpdateFilter: ((EntryFilter) -> EntryFilter) -> Unit,
    onClearFilter: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onBulkDelete: () -> Unit,
    onBulkCategory: (String) -> Unit,
    onBulkTag: (String) -> Unit,
    onBulkDate: (Long) -> Unit,
    onBulkMove: (String) -> Unit,
    onOpenEntry: (String) -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showBulkSheet by remember { mutableStateOf(false) }

    val sheetOpen = showFilterSheet || showSortSheet || showBulkSheet
    BackHandler(enabled = sheetOpen) {
        showFilterSheet = false
        showSortSheet = false
        showBulkSheet = false
    }

    Box(Modifier.fillMaxSize().background(Palette.Bone)) {
        Column(Modifier.fillMaxSize()) {
            if (state.selectionMode) {
                ScreenHeader(
                    title = "${state.selected.size} selected",
                    meta = "CHOOSE AN ACTION",
                    actionLabel = "DONE",
                    onAction = onClearSelection,
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonoButton("Actions", { showBulkSheet = true })
                    MonoButton("Delete", onBulkDelete, filled = true)
                }
            } else {
                ScreenHeader(
                    title = "Ledger",
                    meta = "${state.rows.size} ENTRIES · ${state.filtered.size} SHOWN",
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconAction(Icons.Outlined.FilterList, "Filter entries", onClick = { showFilterSheet = true })
                    IconAction(Icons.Outlined.Sort, "Sort entries", onClick = { showSortSheet = true })
                    if (state.filter.isActive) {
                        MonoButton("Clear filters", onClearFilter)
                    }
                }
            }

            SearchBar(
                query = state.filter.query,
                onQueryChange = { value -> onUpdateFilter { it.copy(query = value) } },
            )

            TotalsStrip(
                gave = state.gave,
                took = state.took,
                count = state.filtered.size,
                settings = settings,
            )

            val rows = state.filtered
            if (rows.isEmpty()) {
                Column(Modifier.weight(1f)) {
                    EmptyNote(
                        title = if (state.rows.isEmpty()) "No entries yet" else "Nothing matches",
                        body = if (state.rows.isEmpty()) {
                            "Every time money moves, add an entry. Repayments are entries too."
                        } else {
                            "Adjust or clear the filters."
                        },
                    )
                }
            } else {
                // Group headers need the previous row's key, so the list is walked once.
                val headers = remember(rows, state.filter.group, peopleNames) {
                    rows.mapIndexed { index, row ->
                        val key = state.filter.groupKey(row.entry.toLedger(), peopleNames)
                        val previous = if (index == 0) null else {
                            state.filter.groupKey(rows[index - 1].entry.toLedger(), peopleNames)
                        }
                        if (key != null && key != previous) key else null
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    items(rows, key = { it.entry.id }) { row ->
                        val index = rows.indexOf(row)
                        Column {
                            headers.getOrNull(index)?.let { header ->
                                GroupHeader(header)
                            }
                            LedgerRowItem(
                                row = row,
                                settings = settings,
                                selected = state.selected.contains(row.entry.id),
                                selectionMode = state.selectionMode,
                                onClick = {
                                    if (state.selectionMode) onToggleSelect(row.entry.id)
                                    else onOpenEntry(row.entry.id)
                                },
                                onLongClick = { onToggleSelect(row.entry.id) },
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    if (showSortSheet) {
        InkSheet(
            title = "Sort and group",
            actions = buildList {
                EntrySort.entries.forEach { option ->
                    add(
                        SheetAction(
                            label = option.label,
                            hint = if (option == state.filter.sort) "ON" else null,
                            onClick = { onUpdateFilter { it.copy(sort = option) } },
                        )
                    )
                }
                EntryGroup.entries.forEach { option ->
                    add(
                        SheetAction(
                            label = "Group: ${option.label}",
                            hint = if (option == state.filter.group) "ON" else null,
                            onClick = { onUpdateFilter { it.copy(group = option) } },
                        )
                    )
                }
            },
            onDismiss = { showSortSheet = false },
        )
    }

    if (showBulkSheet) {
        InkSheet(
            title = "${state.selected.size} selected",
            actions = listOf(
                SheetAction("Change category to Food") { onBulkCategory(Categories.FOOD) },
                SheetAction("Add tag \"reviewed\"") { onBulkTag("reviewed") },
                SheetAction("Move to today") { onBulkDate(DateUtil.todayEpochDay()) },
                SheetAction("Delete") { onBulkDelete() },
            ),
            onDismiss = { showBulkSheet = false },
        )
    }

    if (showFilterSheet) {
        FilterSheet(
            filter = state.filter,
            peopleNames = peopleNames,
            presets = state.presets,
            onUpdate = onUpdateFilter,
            onClear = onClearFilter,
            onSavePreset = onSavePreset,
            onApplyPreset = onApplyPreset,
            onDeletePreset = onDeletePreset,
            onDismiss = { showFilterSheet = false },
        )
    }
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .height(46.dp)
            .leafBlock(Palette.Accents[2], Palette.Faint, radius = 23.dp, tight = 6.dp)
            .padding(start = 20.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonoLabel("SEARCH", size = 8, color = Palette.Faint)
        Spacer(Modifier.width(12.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, color = Palette.Ink),
            cursorBrush = SolidColor(Palette.Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) Text("notes, tags, categories, amounts", fontSize = 14.sp, color = Palette.Faint)
                inner()
            },
        )
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(10.dp))
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Clear search",
                tint = Palette.Ink,
                modifier = Modifier.size(18.dp).clickable { onQueryChange("") },
            )
        }
    }
}

@Composable
private fun GroupHeader(title: String) {
    Column {
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MonoLabel(title.uppercase(), color = Palette.Ink, size = 8)
        }
    }
}

@Composable
private fun TotalsStrip(
    gave: Long,
    took: Long,
    count: Int,
    settings: AppSettings,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .leafBlock(MaterialTheme.colorScheme.primaryContainer, Palette.Faint, radius = 22.dp, tight = 6.dp)
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            MonoLabel("I GAVE", color = Palette.Muted, size = 8)
            Text(
                text = if (settings.hideAmounts) "••••" else Money.toCompact(gave),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Palette.Gave,
            )
        }
        Column {
            MonoLabel("I TOOK", color = Palette.Muted, size = 8)
            Text(
                text = if (settings.hideAmounts) "••••" else Money.toCompact(took),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Palette.Owed,
            )
        }
        Column {
            MonoLabel("NET", color = Palette.Muted, size = 8)
            Text(
                text = if (settings.hideAmounts) "••••" else Money.toCompact(gave - took),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = when {
                    gave - took > 0L -> Palette.Gave
                    gave - took < 0L -> Palette.Owed
                    else -> Palette.Settled
                },
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            MonoLabel("ENTRIES", color = Palette.Muted, size = 8)
            Text(count.toString(), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LedgerRowItem(
    row: LedgerRow,
    settings: AppSettings,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val entry = row.entry
    val direction = Direction.fromStorage(entry.direction)
    val kind = EntryKind.fromStorage(entry.kind)
    val tint = when {
        selected -> MaterialTheme.colorScheme.secondaryContainer
        direction == Direction.GAVE -> Palette.GaveWash
        else -> Palette.OwedWash
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .leafBlock(tint, spineFor(direction), strength = if (selected) 2.4f else 1f)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            // A selection mark drawn in the app's own language, not a Material checkbox.
            Box(
                Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) Palette.Ink else androidx.compose.ui.graphics.Color.Transparent)
                    .border(
                        1.dp,
                        if (selected) Palette.Ink else Palette.Faint,
                        RoundedCornerShape(6.dp),
                    )
                    .clickable { onClick() },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Text("✓", fontSize = 12.sp, color = Palette.Paper)
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = row.personName.ifBlank { "Unknown" },
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Palette.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            MonoLabel(
                text = buildString {
                    append(DateUtil.formatMedium(entry.date).uppercase())
                    append(" · ")
                    append(Categories.displayNameFor(entry.category).uppercase())
                    if (kind == EntryKind.SETTLEMENT) append(" · SETTLEMENT")
                    if (kind == EntryKind.SPLIT) append(" · SPLIT")
                },
                color = Palette.Muted,
                size = 7,
            )
            if (entry.note.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = entry.note,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = Palette.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        AmountColumn(
            minor = entry.amount,
            symbol = settings.currencySymbol,
            direction = direction,
            hide = settings.hideAmounts,
            size = 14f,
            minWidth = 92.dp,
        )
    }
}

@Composable
private fun FilterSheet(
    filter: EntryFilter,
    peopleNames: Map<String, String>,
    presets: List<com.sarim.khata.data.FilterPresetEntity>,
    onUpdate: ((EntryFilter) -> EntryFilter) -> Unit,
    onClear: () -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var presetName by remember { mutableStateOf("") }
    var minText by remember { mutableStateOf(filter.minAmount?.let { Money.toPlain(it).removeSuffix(".00") } ?: "") }
    var maxText by remember { mutableStateOf(filter.maxAmount?.let { Money.toPlain(it).removeSuffix(".00") } ?: "") }

    BackHandler(enabled = true) { onDismiss() }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .clickable(onClick = onDismiss),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(enabled = false) {}
                .padding(bottom = 16.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 12.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        RoundedCornerShape(2.dp),
                    ),
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Filters",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MonoButton("Reset", onClear)
            }

            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                FilterSection("DIRECTION") {
                    ChipRow {
                        Chip("Both", filter.direction == null) { onUpdate { it.copy(direction = null) } }
                        Direction.entries.forEach { direction ->
                            Chip(
                                label = if (direction == Direction.GAVE) "I gave" else "I took",
                                selected = filter.direction == direction,
                                onClick = { onUpdate { it.copy(direction = direction) } },
                            )
                        }
                    }
                }

                FilterSection("PERSON") {
                    ChipRow {
                        Chip("Everyone", filter.personId == null) { onUpdate { it.copy(personId = null) } }
                        peopleNames.entries.take(12).forEach { (id, name) ->
                            Chip(name, filter.personId == id) { onUpdate { it.copy(personId = id) } }
                        }
                    }
                }

                FilterSection("CATEGORY") {
                    ChipRow {
                        Chip("Any", filter.category == null) { onUpdate { it.copy(category = null) } }
                        Categories.BUILT_IN.forEach { category ->
                            Chip(category.displayName, filter.category == category.key) {
                                onUpdate { it.copy(category = category.key) }
                            }
                        }
                    }
                }

                FilterSection("AMOUNT RANGE") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LeafInput(
                            value = minText,
                            placeholder = "min",
                            onChange = { value ->
                                minText = value
                                onUpdate { it.copy(minAmount = Money.parse(value)) }
                            },
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                        )
                        LeafInput(
                            value = maxText,
                            placeholder = "max",
                            onChange = { value ->
                                maxText = value
                                onUpdate { it.copy(maxAmount = Money.parse(value)) }
                            },
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                FilterSection("ONLY SHOW") {
                    ChipRow {
                        Chip("Settlements", filter.onlySettlements) {
                            onUpdate { it.copy(onlySettlements = !it.onlySettlements) }
                        }
                        Chip("Overdue", filter.onlyOverdue) {
                            onUpdate { it.copy(onlyOverdue = !it.onlyOverdue) }
                        }
                        Chip("Has due date", filter.onlyWithDueDate) {
                            onUpdate { it.copy(onlyWithDueDate = !it.onlyWithDueDate) }
                        }
                        Chip("Has attachments", filter.onlyWithAttachments) {
                            onUpdate { it.copy(onlyWithAttachments = !it.onlyWithAttachments) }
                        }
                    }
                }

                if (presets.isNotEmpty()) {
                    FilterSection("SAVED FILTERS") {
                        presets.forEach { preset ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = preset.name,
                                    fontSize = 15.sp,
                                    color = Palette.Ink,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onApplyPreset(preset.filterJson) }
                                        .padding(vertical = 12.dp),
                                )
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Delete ${preset.name}",
                                    tint = Palette.Faint,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { onDeletePreset(preset.id) },
                                )
                            }
                        }
                    }
                }

                FilterSection("SAVE THIS FILTER") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LeafInput(
                            value = presetName,
                            placeholder = "name",
                            onChange = { presetName = it },
                            keyboardType = KeyboardType.Text,
                            modifier = Modifier.weight(1f),
                        )
                        MonoButton(
                            label = "Save",
                            onClick = {
                                if (presetName.isNotBlank()) {
                                    onSavePreset(presetName)
                                    presetName = ""
                                }
                            },
                            enabled = presetName.isNotBlank(),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun FilterSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 10.dp)) {
        MonoLabel(
            text = title,
            color = Palette.Muted,
            size = 8,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        content()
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
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Palette.Ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun LeafInput(
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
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

