package com.sarim.khata.ui.items

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.sarim.khata.data.PersonEntity
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.ItemDraft
import com.sarim.khata.domain.ItemRow
import com.sarim.khata.domain.ItemState
import com.sarim.khata.domain.Money
import com.sarim.khata.ui.components.Avatar
import com.sarim.khata.ui.components.BottomAction
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.Hairline
import com.sarim.khata.ui.components.InkSheet
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.KhataSnackbarHost
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.SheetAction
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/** Which slice of the stuff list is showing. */
enum class ItemFilter(val label: String) {
    OUTSTANDING("Still out"),
    LENT("I lent"),
    BORROWED("I borrowed"),
    RETURNED("Returned"),
    ALL("Everything"),
}

/**
 * Things lent and borrowed, separate from money.
 *
 * A drill comes back as a drill, not as a repayment, so nothing here touches a
 * balance. A thing is returned, never deleted, so the history of who had what stays
 * readable.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ItemsScreen(
    items: List<ItemRow>,
    people: List<PersonEntity>,
    settings: AppSettings,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onAdd: (ItemDraft) -> Unit,
    onMarkReturned: (String) -> Unit,
    onMarkNotReturned: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpenPerson: (String) -> Unit,
) {
    var filter by remember { mutableStateOf(ItemFilter.OUTSTANDING) }
    var query by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var contextItem by remember { mutableStateOf<ItemRow?>(null) }

    val sheetOpen = showEditor || contextItem != null
    BackHandler(enabled = sheetOpen) {
        showEditor = false
        contextItem = null
    }

    val visible = remember(items, filter, query) {
        items.filter { row ->
            val matchesFilter = when (filter) {
                ItemFilter.OUTSTANDING -> row.isOutstanding
                ItemFilter.LENT -> row.isOutstanding && row.state == ItemState.LENT
                ItemFilter.BORROWED -> row.isOutstanding && row.state == ItemState.BORROWED
                ItemFilter.RETURNED -> row.isReturned
                ItemFilter.ALL -> true
            }
            matchesFilter && com.sarim.khata.domain.Text.matchesAllWords(
                buildString {
                    append(row.name).append(' ')
                    append(row.personName).append(' ')
                    append(row.description).append(' ')
                    append(row.tags.joinToString(" "))
                },
                query,
            )
        }
    }

    val lentOut = items.count { it.isOutstanding && it.state == ItemState.LENT }
    val borrowedIn = items.count { it.isOutstanding && it.state == ItemState.BORROWED }
    val overdue = items.count { it.isOverdue }

    Box(Modifier.fillMaxSize().background(Palette.Bone)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Stuff",
                meta = "$lentOut OUT WITH OTHERS · $borrowedIn WITH ME · $overdue OVERDUE",
                actionLabel = "BACK",
                onAction = onBack,
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ItemFilter.entries) { option ->
                    Chip(option.label, filter == option) { filter = option }
                }
            }

            SearchBar(query) { query = it }

            if (visible.isEmpty()) {
                Column(Modifier.weight(1f)) {
                    EmptyNote(
                        title = when {
                            items.isEmpty() -> "Nothing lent or borrowed"
                            filter == ItemFilter.OUTSTANDING -> "Everything is back"
                            else -> "Nothing matches"
                        },
                        body = when {
                            items.isEmpty() -> "Add a thing whenever you lend or borrow one, so you always know who has what."
                            filter == ItemFilter.OUTSTANDING -> "Nothing is out at the moment."
                            else -> "Try another filter or clear the search."
                        },
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    items(visible, key = { it.id }) { row ->
                        ItemRowBlock(
                            row = row,
                            settings = settings,
                            onClick = { contextItem = row },
                            onOpenPerson = { onOpenPerson(row.personId) },
                        )
                    }
                }
            }
        }

        BottomAction(
            label = "Add a thing",
            icon = Icons.Outlined.Add,
            onClick = { showEditor = true },
            modifier = Modifier.align(Alignment.BottomEnd),
            bottomInset = 24.dp,
        )

        KhataSnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    contextItem?.let { target ->
        InkSheet(
            title = target.name,
            actions = buildList {
                if (target.isOutstanding) {
                    add(SheetAction("Mark as returned") { onMarkReturned(target.id) })
                } else {
                    add(SheetAction("Mark as out again") { onMarkNotReturned(target.id) })
                }
                add(SheetAction("Open ${target.personName}") { onOpenPerson(target.personId) })
                add(SheetAction("Delete") { onDelete(target.id) })
            },
            onDismiss = { contextItem = null },
        )
    }

    if (showEditor) {
        ItemEditorSheet(
            people = people,
            onSave = { draft ->
                onAdd(draft)
                showEditor = false
            },
            onDismiss = { showEditor = false },
        )
    }
}

@Composable
private fun ItemRowBlock(
    row: ItemRow,
    settings: AppSettings,
    onClick: () -> Unit,
    onOpenPerson: () -> Unit,
) {
    val lent = row.state == ItemState.LENT
    val spine = if (lent) Palette.Gave else Palette.Owed
    val tint = when {
        row.isReturned -> Palette.Accents[2]
        lent -> Palette.GaveWash
        else -> Palette.OwedWash
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .leafBlock(tint, if (row.isReturned) Palette.Faint else spine, strength = if (row.isReturned) 0.8f else 1.4f)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = row.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (row.isReturned) Palette.Muted else Palette.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                MonoLabel(
                    text = if (lent) "THEY HAVE MINE" else "I HAVE THEIRS",
                    color = if (row.isReturned) Palette.Faint else spine,
                    size = 7,
                )
            }
            if (row.quantity > 1) {
                MonoLabel("×${row.quantity}", color = Palette.Muted, size = 9)
            }
        }

        if (row.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = row.description,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = Palette.Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.clickable(onClick = onOpenPerson),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(row.personName, 0, size = 22.dp)
                Spacer(Modifier.width(6.dp))
                Text(row.personName, fontSize = 13.sp, color = Palette.Ink, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            MonoLabel(
                text = row.durationLabel().uppercase(),
                color = if (row.isOverdue) MaterialTheme.colorScheme.error else Palette.Muted,
                size = 7,
            )
        }

        if (row.isReturned) {
            Spacer(Modifier.height(4.dp))
            MonoLabel(
                text = "RETURNED ${DateUtil.formatShort(row.returnedAt!!).uppercase()}",
                color = Palette.Faint,
                size = 7,
            )
        } else if (row.isOverdue) {
            Spacer(Modifier.height(4.dp))
            MonoLabel(
                text = "OVERDUE SINCE ${DateUtil.formatShort(row.dueDate!!).uppercase()}",
                color = MaterialTheme.colorScheme.error,
                size = 7,
            )
        } else if (row.dueDate != null) {
            Spacer(Modifier.height(4.dp))
            MonoLabel("DUE ${DateUtil.formatShort(row.dueDate).uppercase()}", color = Palette.Faint, size = 7)
        }

        if (row.condition.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            MonoLabel("CONDITION: ${row.condition.uppercase()}", color = Palette.Faint, size = 7)
        }
        if (row.estimatedValue > 0L) {
            Spacer(Modifier.height(2.dp))
            MonoLabel(
                "WORTH ABOUT ${settings.currencySymbol} ${Money.toCompact(row.estimatedValue)}",
                color = Palette.Faint,
                size = 7,
            )
        }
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
        Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            tint = Palette.Faint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, color = Palette.Ink),
            cursorBrush = SolidColor(Palette.Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) Text("thing, person, tag", fontSize = 14.sp, color = Palette.Faint)
                inner()
            },
        )
        if (query.isNotEmpty()) {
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

/** The sheet for adding a thing. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ItemEditorSheet(
    people: List<PersonEntity>,
    onSave: (ItemDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(ItemState.LENT) }
    var personId by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var value by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf<Long?>(null) }
    var showPersonPicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val person = people.firstOrNull { it.id == personId }
    val canSave = name.isNotBlank() && personId.isNotBlank()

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
            Text(
                text = "Add a thing",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 10.dp),
            )

            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                // Which way it went.
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ItemState.entries.forEach { option ->
                        val active = state == option
                        val tint = if (option == ItemState.LENT) Palette.Gave else Palette.Owed
                        Column(
                            Modifier
                                .weight(1f)
                                .height(58.dp)
                                .leafBlock(
                                    tint = if (active) tint else Palette.Accents[2],
                                    spine = if (active) tint else Palette.Faint,
                                    radius = 20.dp,
                                    tight = 6.dp,
                                    strength = if (active) 2.2f else 0.8f,
                                )
                                .clickable { state = option }
                                .padding(start = 18.dp, end = 12.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = option.label,
                                fontSize = 15.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) tint else Palette.Muted,
                            )
                            MonoLabel(
                                text = if (option == ItemState.LENT) "THEY HAVE MINE" else "I HAVE THEIRS",
                                color = if (active) tint else Palette.Faint,
                                size = 7,
                            )
                        }
                    }
                }

                // The person field is a picker, not a text box. Routing it through the
                // text Field meant tapping it only focused an input, and the picker never
                // opened - the one control you must use to save was dead.
                PickerField(
                    label = "WHO",
                    value = person?.name,
                    placeholder = "choose a person",
                    isError = person == null,
                    onClick = { showPersonPicker = true },
                )
                Field("WHAT IS IT", "e.g. drill, charger, book", false, name) { name = it }
                Field("DETAILS", "optional", false, description) { description = it }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Field(
                        label = "HOW MANY",
                        placeholder = "1",
                        isError = false,
                        value = quantity,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    ) { quantity = it }
                    Field(
                        label = "WORTH (OPTIONAL)",
                        placeholder = "0",
                        isError = false,
                        value = value,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                    ) { value = it }
                }
                Field("CONDITION", "optional", false, condition) { condition = it }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonoButton(
                        label = dueDate?.let { "Due ${DateUtil.formatShort(it)}" } ?: "No due date",
                        onClick = { showDuePicker = true },
                        modifier = Modifier.weight(1f),
                    )
                    if (dueDate != null) {
                        MonoButton("Clear", { dueDate = null })
                    }
                }

                error?.let {
                    MonoLabel(
                        it.uppercase(),
                        color = MaterialTheme.colorScheme.error,
                        size = 8,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    )
                }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MonoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
                    MonoButton(
                        label = "Save",
                        onClick = {
                            onSave(
                                ItemDraft(
                                    personId = personId,
                                    name = name,
                                    description = description,
                                    state = state,
                                    condition = condition,
                                    estimatedValue = Money.parse(value) ?: 0L,
                                    quantity = quantity.toIntOrNull() ?: 1,
                                    dueDate = dueDate,
                                )
                            )
                        },
                        enabled = canSave,
                        filled = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showPersonPicker) {
        InkSheet(
            title = "Who has it?",
            actions = people.map { p ->
                SheetAction(p.name) {
                    personId = p.id
                    error = null
                }
            },
            onDismiss = { showPersonPicker = false },
        )
    }

    if (showDuePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (dueDate ?: DateUtil.todayEpochDay()) * 86_400_000L
        )
        DatePickerDialog(
            onDismissRequest = { showDuePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { dueDate = it / 86_400_000L }
                        showDuePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDuePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun PickerField(
    label: String,
    value: String?,
    placeholder: String,
    isError: Boolean,
    onClick: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        MonoLabel(label, color = if (isError) MaterialTheme.colorScheme.error else Palette.Muted, size = 8)
        Spacer(Modifier.height(5.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .leafBlock(
                    Palette.Accents[2],
                    if (isError) MaterialTheme.colorScheme.error else Palette.Faint,
                    radius = 20.dp,
                    tight = 6.dp,
                )
                .clickable(onClick = onClick)
                .padding(start = 18.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value ?: placeholder,
                fontSize = 14.sp,
                color = when {
                    value != null -> Palette.Ink
                    isError -> MaterialTheme.colorScheme.error
                    else -> Palette.Faint
                },
                modifier = Modifier.weight(1f),
            )
            Text("CHOOSE", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Palette.Muted)
        }
    }
}

@Composable
private fun Field(
    label: String,
    placeholder: String,
    isError: Boolean,
    value: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit = {},
) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        MonoLabel(label, color = if (isError) MaterialTheme.colorScheme.error else Palette.Muted, size = 8)
        Spacer(Modifier.height(5.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .leafBlock(
                    Palette.Accents[2],
                    if (isError) MaterialTheme.colorScheme.error else Palette.Faint,
                    radius = 20.dp,
                    tight = 6.dp,
                )
                .padding(start = 18.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, color = Palette.Ink),
                cursorBrush = SolidColor(Palette.Ink),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            fontSize = 14.sp,
                            color = if (isError) MaterialTheme.colorScheme.error else Palette.Faint,
                        )
                    }
                    inner()
                },
            )
        }
    }
}

