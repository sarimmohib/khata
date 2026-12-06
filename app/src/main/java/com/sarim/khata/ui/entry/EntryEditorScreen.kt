package com.sarim.khata.ui.entry

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.PreviewVerdict
import com.sarim.khata.ui.EntryEditorState
import com.sarim.khata.ui.components.Avatar
import com.sarim.khata.ui.components.EmptyNote
import com.sarim.khata.ui.components.Hairline
import com.sarim.khata.ui.components.InkSheet
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.SheetAction
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.components.categoryHue
import com.sarim.khata.ui.components.spineFor
import com.sarim.khata.ui.theme.AmountTextStyle
import com.sarim.khata.ui.theme.Palette

/**
 * Add or edit one entry.
 *
 * Two things this screen is careful about:
 *
 * - **It always knows who.** Opened without a person it shows a chooser, and the
 *   entry cannot be saved until someone is picked.
 * - **It never guesses a category.** A category is only pre-filled when that person
 *   has a default of their own; otherwise the picker starts empty and says so, so
 *   nothing is quietly filed under Food.
 *
 * The balance preview shows what the entry does to the person's balance, and says
 * plainly when it settles or overshoots. Original entries are never touched — a
 * repayment is just this screen with the other direction selected.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryEditorScreen(
    state: EntryEditorState,
    settings: AppSettings,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onUpdate: ((EntryEditorState) -> EntryEditorState) -> Unit,
    onPickPerson: (String) -> Unit,
    onSave: (Boolean) -> Unit,
    /** Saves the current fields as a reusable template. */
    onSaveAsTemplate: ((String) -> Unit)? = null,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }
    var showPersonPicker by remember { mutableStateOf(false) }
    var showTemplatePrompt by remember { mutableStateOf(false) }
    var tagDraft by remember { mutableStateOf("") }

    BackHandler(enabled = showPersonPicker) { showPersonPicker = false }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = if (state.isNew) "New entry" else "Edit entry",
            meta = if (state.personName.isBlank()) "CHOOSE WHO" else state.personName.uppercase(),
            actionLabel = "BACK",
            onAction = onBack,
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---- Who -------------------------------------------------------
            PersonField(
                name = state.personName,
                onClick = { showPersonPicker = true },
            )

            // ---- Direction -------------------------------------------------
            DirectionSwitch(
                selected = state.direction,
                onSelect = { direction -> onUpdate { it.copy(direction = direction) } },
            )
            MonoLabel(
                text = if (state.direction == Direction.GAVE) {
                    "THEY WILL OWE YOU THIS"
                } else {
                    "YOU WILL OWE THEM THIS"
                },
                color = Palette.Muted,
                size = 8,
                modifier = Modifier.padding(horizontal = 24.dp),
            )

            // ---- Amount ----------------------------------------------------
            AmountField(
                text = state.amountText,
                symbol = settings.currencySymbol,
                error = state.error,
                onChange = { value -> onUpdate { it.copy(amountText = value, error = null) } },
            )
            if (state.recentAmounts.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.recentAmounts.take(6).forEach { amount ->
                        Chip(
                            label = Money.toCompact(amount),
                            selected = state.amount == amount,
                            onClick = {
                                onUpdate { it.copy(amountText = Money.toPlain(amount).removeSuffix(".00")) }
                            },
                        )
                    }
                }
            }

            // ---- Balance preview -------------------------------------------
            if (state.personId.isNotBlank() && (state.amount ?: 0L) > 0L) {
                BalancePreview(state = state, settings = settings)
            }

            // ---- Category --------------------------------------------------
            Column {
                MonoLabel(
                    text = "CATEGORY",
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                if (state.category.isBlank()) {
                    Text(
                        text = "Nothing picked yet — tap one so this entry is easy to find later.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = Palette.Muted,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val all = Categories.BUILT_IN.map { it.key to it.displayName } +
                        state.customCategories.map { it.key to it.displayName }
                    all.forEach { (key, label) ->
                        // Each category is its own hue, so the picker reads as a wheel
                        // rather than a grey list.
                        val hue = categoryHue(key)
                        CategoryChip(
                            label = label,
                            selected = state.category.equals(key, ignoreCase = true),
                            wash = hue.wash,
                            text = hue.text,
                            strong = hue.strong,
                            onClick = { onUpdate { it.copy(category = key) } },
                        )
                    }
                }
            }

            // ---- Tags ------------------------------------------------------
            Column {
                MonoLabel(
                    text = "TAGS",
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                if (state.tags.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.tags.forEach { tag ->
                            Chip(
                                label = tag,
                                selected = true,
                                onClick = { onUpdate { it.copy(tags = it.tags - tag) } },
                                trailing = true,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LeafField(
                        value = tagDraft,
                        placeholder = "add a tag",
                        onChange = { tagDraft = it },
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                        modifier = Modifier.weight(1f),
                    )
                    MonoButton(
                        label = "Add",
                        onClick = {
                            val clean = tagDraft.trim()
                            if (clean.isNotEmpty() && !state.tags.contains(clean)) {
                                onUpdate { it.copy(tags = it.tags + clean) }
                            }
                            tagDraft = ""
                        },
                        enabled = tagDraft.isNotBlank(),
                    )
                }
                if (state.recentTags.any { !state.tags.contains(it) }) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.recentTags.filterNot { state.tags.contains(it) }.take(8).forEach { tag ->
                            Chip(label = tag, selected = false, onClick = { onUpdate { it.copy(tags = it.tags + tag) } })
                        }
                    }
                }
            }

            // ---- Note ------------------------------------------------------
            Column {
                MonoLabel(
                    text = "NOTE",
                    color = Palette.Muted,
                    size = 8,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(6.dp))
                LeafField(
                    value = state.note,
                    placeholder = "what was it for?",
                    onChange = { value -> onUpdate { it.copy(note = value) } },
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Default,
                    singleLine = false,
                    minHeight = 84.dp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                )
            }

            // ---- Dates -----------------------------------------------------
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MonoButton(
                    label = DateUtil.formatMedium(state.date),
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f),
                )
                MonoButton(
                    label = state.dueDate?.let { "Due ${DateUtil.formatShort(it)}" } ?: "No due date",
                    onClick = { showDuePicker = true },
                    modifier = Modifier.weight(1f),
                )
            }
            if (state.dueDate != null) {
                TextButton(
                    onClick = { onUpdate { it.copy(dueDate = null) } },
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Text("Clear due date", fontSize = 13.sp, color = Palette.Muted)
                }
            }

            if (state.kind != EntryKind.NORMAL) {
                MonoLabel(
                    text = when (state.kind) {
                        EntryKind.SETTLEMENT -> "MARKED AS A SETTLEMENT"
                        EntryKind.SPLIT -> "PART OF A SPLIT BILL"
                        EntryKind.RECURRING -> "CREATED BY A RECURRING RULE"
                        EntryKind.NOTE -> "A NOTE WITH NO AMOUNT"
                        EntryKind.NORMAL -> ""
                    },
                    color = Palette.Teal,
                    size = 8,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }

        // ---- Save ----------------------------------------------------------
        Column(Modifier.fillMaxWidth().background(Palette.Paper)) {
            Hairline()
            Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                if (state.needsPerson) {
                    MonoLabel("PICK A PERSON FIRST", color = MaterialTheme.colorScheme.error, size = 8)
                    Spacer(Modifier.height(8.dp))
                }
                MonoButton(
                    label = if (state.isNew) "Save entry" else "Save changes",
                    onClick = { onSave(false) },
                    enabled = state.canSave,
                    filled = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.isNew) {
                    Spacer(Modifier.height(8.dp))
                    MonoButton(
                        label = "Save and add another",
                        onClick = { onSave(true) },
                        enabled = state.canSave,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Saving a shape to reuse. Only offered once the entry is valid,
                    // because a template of nothing is not worth keeping.
                    if (onSaveAsTemplate != null) {
                        Spacer(Modifier.height(8.dp))
                        MonoButton(
                            label = "Save as a template",
                            onClick = { showTemplatePrompt = true },
                            enabled = state.canSave,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    if (showPersonPicker) {
        PersonPickerSheet(
            people = people,
            onPick = { id ->
                onPickPerson(id)
                showPersonPicker = false
            },
            onDismiss = { showPersonPicker = false },
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = state.date * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onUpdate { it.copy(date = millis / 86_400_000L) }
                        }
                        showDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = pickerState) }
    }

    if (showDuePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (state.dueDate ?: state.date) * 86_400_000L
        )
        DatePickerDialog(
            onDismissRequest = { showDuePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onUpdate { it.copy(dueDate = millis / 86_400_000L) }
                        }
                        showDuePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDuePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = pickerState) }
    }

    if (showTemplatePrompt && onSaveAsTemplate != null) {
        com.sarim.khata.ui.common.TextPromptDialog(
            title = "Save as a template",
            label = "Name it",
            initial = state.note.take(30).ifBlank { "Template" },
            confirmLabel = "Save",
            onConfirm = { name ->
                onSaveAsTemplate(name)
                showTemplatePrompt = false
            },
            onDismiss = { showTemplatePrompt = false },
        )
    }
}

/** The "who" row. Empty means the entry has no person yet. */
@Composable
private fun PersonField(name: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .height(60.dp)
            .leafBlock(
                tint = MaterialTheme.colorScheme.primaryContainer,
                spine = if (name.isBlank()) MaterialTheme.colorScheme.error else Palette.Faint,
                radius = 22.dp,
                tight = 6.dp,
            )
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (name.isBlank()) {
            Icon(
                Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Who is this with?",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            MonoLabel("CHOOSE", color = MaterialTheme.colorScheme.error, size = 8)
        } else {
            Avatar(name, 0, size = 34.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Palette.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            MonoLabel("CHANGE", color = Palette.Muted, size = 8)
        }
    }
}

/** The two-way switch, coloured by what each side means. */
@Composable
private fun DirectionSwitch(selected: Direction, onSelect: (Direction) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Direction.entries.forEach { direction ->
            val active = selected == direction
            val tint = if (direction == Direction.GAVE) Palette.Gave else Palette.Owed
            Column(
                Modifier
                    .weight(1f)
                    .height(64.dp)
                    .leafBlock(
                        tint = if (active) tint else Palette.Accents[2],
                        spine = if (active) tint else Palette.Faint,
                        radius = 20.dp,
                        tight = 6.dp,
                        strength = if (active) 2.2f else 0.8f,
                    )
                    .clickable { onSelect(direction) }
                    .padding(start = 18.dp, end = 12.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (direction == Direction.GAVE) "I gave" else "I took",
                    fontSize = 17.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) tint else Palette.Muted,
                )
                Spacer(Modifier.height(2.dp))
                MonoLabel(
                    text = if (direction == Direction.GAVE) "THEY OWE ME" else "I OWE THEM",
                    color = if (active) tint else Palette.Faint,
                    size = 7,
                )
            }
        }
    }
}

@Composable
private fun AmountField(
    text: String,
    symbol: String,
    error: String?,
    onChange: (String) -> Unit,
) {
    Column(Modifier.padding(horizontal = 10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .leafBlock(
                    tint = Palette.Accents[2],
                    spine = if (error != null) MaterialTheme.colorScheme.error else Palette.Faint,
                    radius = 22.dp,
                    tight = 6.dp,
                )
                .padding(start = 20.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel(symbol.uppercase(), color = Palette.Muted, size = 9)
            Spacer(Modifier.width(12.dp))
            BasicTextField(
                value = text,
                onValueChange = onChange,
                singleLine = true,
                textStyle = AmountTextStyle.copy(fontSize = 24.sp, color = Palette.Ink),
                cursorBrush = SolidColor(Palette.Ink),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (text.isEmpty()) {
                        Text("0.00", style = AmountTextStyle.copy(fontSize = 24.sp), color = Palette.Faint)
                    }
                    inner()
                },
            )
        }
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            MonoLabel(error.uppercase(), color = MaterialTheme.colorScheme.error, size = 8)
        }
    }
}

/** A single-line or multi-line field on a leaf surface. */
@Composable
private fun LeafField(
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minHeight: androidx.compose.ui.unit.Dp = 48.dp,
) {
    Row(
        modifier
            .heightIn(min = minHeight)
            .leafBlock(Palette.Accents[2], Palette.Faint, radius = 20.dp, tight = 6.dp)
            .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = singleLine,
            textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 15.sp, color = Palette.Ink),
            cursorBrush = SolidColor(Palette.Ink),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (value.isEmpty()) Text(placeholder, fontSize = 14.sp, color = Palette.Faint)
                inner()
            },
        )
    }
}

/** A selectable pill. */
@Composable
private fun Chip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    trailing: Boolean = false,
) {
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
        )
        if (trailing) {
            Spacer(Modifier.width(5.dp))
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Remove $label",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

/**
 * A category pill, coloured by that category's own hue.
 *
 * Unselected it shows the wash, so the picker is colourful without shouting;
 * selected it gains a saturated dot, so the current choice is unmistakable.
 */
@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    wash: androidx.compose.ui.graphics.Color,
    text: androidx.compose.ui.graphics.Color,
    strong: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(wash)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(if (selected) 9.dp else 7.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(strong)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = text,
        )
    }
}

/** Shows what the balance becomes, and whether this entry settles it. */
@Composable
private fun BalancePreview(state: EntryEditorState, settings: AppSettings) {
    val amount = state.amount ?: return
    if (amount <= 0L) return
    val after = state.previewBalance
    val verdict = state.verdict ?: return

    val message = when (verdict) {
        PreviewVerdict.SETTLES -> "This settles the balance exactly."
        PreviewVerdict.FLIPS -> if (after > 0L) {
            "This overshoots: they will owe you ${Money.toCompact(after)} instead."
        } else {
            "This overshoots: you will owe them ${Money.toCompact(-after)} instead."
        }
        PreviewVerdict.PARTIAL -> if (after > 0L) {
            "They will still owe you ${Money.toCompact(after)}."
        } else {
            "You will still owe them ${Money.toCompact(-after)}."
        }
        PreviewVerdict.NO_CHANGE -> "This does not change the balance."
    }
    val tint = when (verdict) {
        PreviewVerdict.SETTLES -> Palette.Violet
        PreviewVerdict.FLIPS -> MaterialTheme.colorScheme.error
        else -> Palette.Muted
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .leafBlock(
                tint = when (verdict) {
                    PreviewVerdict.FLIPS -> MaterialTheme.colorScheme.errorContainer
                    else -> Palette.Accents[2]
                },
                spine = tint,
                radius = 20.dp,
                tight = 6.dp,
            )
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel("BALANCE NOW", color = Palette.Muted, size = 8)
            Text(
                text = if (state.currentBalance == 0L) {
                    "settled"
                } else {
                    "${settings.currencySymbol} ${Money.toGrouped(kotlin.math.abs(state.currentBalance))}"
                },
                style = AmountTextStyle.copy(fontSize = 13.sp),
                color = Palette.Ink,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel("AFTER THIS", color = Palette.Muted, size = 8)
            Text(
                text = if (after == 0L) "settled" else "${settings.currencySymbol} ${Money.toGrouped(kotlin.math.abs(after))}",
                style = AmountTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                color = when {
                    after > 0L -> Palette.Gave
                    after < 0L -> Palette.Owed
                    else -> Palette.Settled
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(message, fontSize = 12.sp, lineHeight = 17.sp, color = tint)
    }
}

/** The chooser shown when an entry has no person yet. */
@Composable
private fun PersonPickerSheet(
    people: List<PersonEntity>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(people, query) {
        if (query.isBlank()) people
        else people.filter { com.sarim.khata.domain.Text.matchesAllWords(it.name, query) }
    }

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
                text = "Who is this entry with?",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 10.dp),
            )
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
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, color = Palette.Ink),
                    cursorBrush = SolidColor(Palette.Ink),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("name", fontSize = 14.sp, color = Palette.Faint)
                        inner()
                    },
                )
            }
            if (filtered.isEmpty()) {
                EmptyNote(
                    title = if (people.isEmpty()) "No one in your khata yet" else "Nobody matches",
                    body = if (people.isEmpty()) {
                        "Add a person first, then come back."
                    } else {
                        "Try a different part of the name."
                    },
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(filtered, key = { it.id }) { person ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clickable { onPick(person.id) }
                                .padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(person.name, person.colorIndex, size = 34.dp)
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = person.name,
                                fontSize = 15.sp,
                                color = Palette.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
