package com.sarim.khata.ui.person

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.Json
import com.sarim.khata.data.PersonDraft
import com.sarim.khata.data.PersonEntity
import com.sarim.khata.domain.Direction
import com.sarim.khata.ui.common.ConfirmDialog
import com.sarim.khata.ui.components.Hairline
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/**
 * Add or edit one person.
 *
 * Three fields and a colour, in the order the book actually needs them: a name so
 * the ledger has someone to belong to, a phone so the call action works from that
 * person's page, and a tint so the avatar is recognisable at a glance.
 *
 * The name is the only thing that is required. A duplicate name is a warning and
 * never a refusal — two people really can share a name, and a book that argues with
 * its owner is a book that gets abandoned. Editing keeps every setting the screen
 * does not show (pinned note, defaults, privacy, contact key) instead of resetting
 * them to their defaults, so opening this screen never quietly changes anything.
 */
@Composable
fun PersonEditorScreen(
    person: PersonEntity?,
    existingNames: List<String>,
    colorCount: Int,
    onBack: () -> Unit,
    onSave: (com.sarim.khata.data.PersonDraft) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val isNew = person == null

    var name by remember(person?.id) { mutableStateOf(person?.name.orEmpty()) }
    var note by remember(person?.id) { mutableStateOf(person?.note.orEmpty()) }
    var phone by remember(person?.id) { mutableStateOf(person?.phone.orEmpty()) }
    var colorIndex by remember(person?.id) { mutableStateOf(person?.colorIndex ?: 0) }
    // The error under the name only appears once the user has actually engaged with
    // it: a blank field on arrival is not a mistake, it is a prompt.
    var attempted by remember(person?.id) { mutableStateOf(false) }
    var touchedName by remember(person?.id) { mutableStateOf(false) }
    var showDelete by remember(person?.id) { mutableStateOf(false) }

    val trimmedName = name.trim()
    val showNameError = trimmedName.isEmpty() && (attempted || touchedName)

    // How many swatches to draw: never more than the palette actually holds, and
    // never zero, so the row can never be drawn empty.
    val availableTints = Palette.Accents.size.coerceAtLeast(1)
    val swatchCount = if (colorCount > 0) colorCount.coerceAtMost(availableTints) else availableTints
    val selectedColor = if (swatchCount > 0) {
        ((colorIndex % swatchCount) + swatchCount) % swatchCount
    } else {
        0
    }

    // A name that is already in the book is worth a word, not a block. The person
    // being edited is not a duplicate of themselves.
    val ownName = person?.name?.trim().orEmpty()
    val duplicateName = trimmedName.isNotEmpty() && existingNames.any { other ->
        val candidate = other.trim()
        candidate.isNotEmpty() &&
            candidate.equals(trimmedName, ignoreCase = true) &&
            !candidate.equals(ownName, ignoreCase = true)
    }

    val buildDraft: (String) -> PersonDraft = { clean ->
        PersonDraft(
            name = clean,
            note = note.trim(),
            phone = phone.trim(),
            colorIndex = colorIndex,
            pinnedNote = person?.pinnedNote.orEmpty(),
            defaultCategory = person?.defaultCategory,
            defaultTags = person?.let { Json.decodeList(it.defaultTags) } ?: emptyList(),
            defaultDirection = person?.let { Direction.fromStorageOrNull(it.defaultDirection) },
            messageLanguage = person?.messageLanguage ?: "en",
            isPrivate = person?.isPrivate ?: false,
            contactLookupKey = person?.contactLookupKey,
        )
    }

    val commit: () -> Unit = {
        attempted = true
        val clean = name.trim()
        if (clean.isNotEmpty()) onSave(buildDraft(clean))
    }

    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = if (isNew) "New person" else "Edit person",
            meta = "NAME, PHONE, COLOUR",
            actionLabel = "BACK",
            onAction = onBack,
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---- Who it will look like -------------------------------------
            PersonPreview(name = name, colorIndex = selectedColor)

            // ---- Name ------------------------------------------------------
            Column {
                FieldLabel("NAME")
                Spacer(Modifier.height(6.dp))
                EditorField(
                    value = name,
                    placeholder = "whose account is this?",
                    onChange = {
                        name = it
                        touchedName = true
                    },
                    modifier = Modifier.padding(horizontal = 24.dp),
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                )
                if (showNameError) {
                    Spacer(Modifier.height(6.dp))
                    MonoLabel(
                        text = "A NAME IS REQUIRED",
                        color = Palette.Owed,
                        size = 8,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }

            if (duplicateName) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = Palette.Faint,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Someone with this name is already in the book. " +
                            "Two people can share a name, so this saves anyway.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = Palette.Muted,
                    )
                }
            }

            // ---- Phone -----------------------------------------------------
            Column {
                FieldLabel("PHONE")
                Spacer(Modifier.height(6.dp))
                EditorField(
                    value = phone,
                    placeholder = "optional, for the call button",
                    onChange = { phone = it },
                    modifier = Modifier.padding(horizontal = 24.dp),
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next,
                )
            }

            // ---- Colour ----------------------------------------------------
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonoLabel("COLOUR", color = Palette.Muted, size = 8)
                    MonoLabel(
                        text = "${selectedColor + 1} OF $swatchCount",
                        color = Palette.Faint,
                        size = 8,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    repeat(swatchCount) { index ->
                        ColorSwatch(
                            index = index,
                            selected = index == selectedColor,
                            onClick = { colorIndex = index },
                        )
                    }
                }
            }

            // ---- Note ------------------------------------------------------
            Column {
                FieldLabel("NOTE")
                Spacer(Modifier.height(6.dp))
                EditorField(
                    value = note,
                    placeholder = "anything worth remembering about them",
                    onChange = { note = it },
                    modifier = Modifier.padding(horizontal = 24.dp),
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Default,
                    singleLine = false,
                    minHeight = 84.dp,
                )
            }

            // ---- What the screen does not change ---------------------------
            if (!isNew) {
                MonoLabel(
                    text = "ENTRIES, DEFAULTS AND PRIVACY STAY AS THEY ARE",
                    color = Palette.Faint,
                    size = 8,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }

        // ---- Save ----------------------------------------------------------
        Column(Modifier.fillMaxWidth().background(Palette.Paper)) {
            Hairline()
            Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                MonoButton(
                    label = if (isNew) "Save person" else "Save changes",
                    onClick = commit,
                    enabled = trimmedName.isNotEmpty(),
                    filled = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!isNew && onDelete != null) {
                    Spacer(Modifier.height(8.dp))
                    MonoButton(
                        label = "Delete person",
                        onClick = { showDelete = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showDelete && onDelete != null) {
        ConfirmDialog(
            title = "Delete ${person?.name.orEmpty().ifBlank { "this person" }}?",
            message = "Their entries go to the trash with them, and the person can be " +
                "restored from there. Nothing is lost for good.",
            confirmLabel = "Delete",
            onConfirm = {
                showDelete = false
                onDelete()
            },
            onDismiss = { showDelete = false },
            destructive = true,
        )
    }
}

/** A small tracked label above a field. */
@Composable
private fun FieldLabel(text: String) {
    MonoLabel(
        text = text,
        color = Palette.Muted,
        size = 8,
        modifier = Modifier.padding(horizontal = 24.dp),
    )
}

/**
 * The avatar exactly as the list will draw it: the chosen tint behind the initials
 * of the typed name, updating as either changes.
 */
@Composable
private fun PersonPreview(name: String, colorIndex: Int) {
    val initials = com.sarim.khata.domain.Text.initials(name)
    val tint = accentTint(colorIndex)
    val ink = accentInk(colorIndex)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .leafBlock(
                tint = tint,
                spine = Palette.Faint,
                radius = 26.dp,
                tight = 6.dp,
                strength = 1.4f,
            )
            .padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(tint),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                color = ink,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            MonoLabel("PREVIEW", color = Palette.Muted, size = 8)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (name.isBlank()) "No name yet" else name.trim(),
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = if (name.isBlank()) Palette.Faint else Palette.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * One tint in the row.
 *
 * The chosen one gets a ring and a check, so the selection is readable without
 * relying on colour alone.
 */
@Composable
private fun ColorSwatch(index: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(accentTint(index))
            .then(
                if (selected) {
                    Modifier.border(2.dp, Palette.Ink, CircleShape)
                } else {
                    Modifier.border(1.dp, Palette.Faint.copy(alpha = 0.55f), CircleShape)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                Icons.Outlined.Check,
                contentDescription = "Selected colour",
                tint = accentInk(index),
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

/** A single-line or multi-line field on the app's leaf surface. */
@Composable
private fun EditorField(
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    singleLine: Boolean = true,
    minHeight: Dp = 48.dp,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .leafBlock(
                tint = Palette.Accents.getOrNull(2) ?: Palette.Wash,
                spine = Palette.Faint,
                radius = 20.dp,
                tight = 6.dp,
            )
            .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = singleLine,
            textStyle = TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = 15.sp,
                color = Palette.Ink,
            ),
            cursorBrush = SolidColor(Palette.Ink),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(placeholder, fontSize = 14.sp, color = Palette.Faint)
                }
                inner()
            },
        )
    }
}

/** The wash for a tint index, wrapping so any stored index is valid. */
@Composable
private fun accentTint(index: Int): Color {
    val accents = Palette.Accents
    if (accents.isEmpty()) return Palette.Wash
    return accents[((index % accents.size) + accents.size) % accents.size]
}

/** The text tone that is readable on [accentTint] for the same index. */
@Composable
private fun accentInk(index: Int): Color {
    val inks = Palette.OnAccents
    if (inks.isEmpty()) return Palette.Ink
    return inks[((index % inks.size) + inks.size) % inks.size]
}
