package com.example.ui.screens

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Note
import com.example.data.Tag
import com.example.ui.components.TagSelectorDialog
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.DividerColor
import com.example.ui.theme.WarmBackground
import com.example.util.DateUtils

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun NoteEditorSheet(
    isOpen: Boolean,
    noteToEdit: Note?,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, isPinned: Boolean) -> Unit,
    onDelete: (Note) -> Unit = {},
    availableTags: List<Tag> = emptyList(),
    initialSelectedTagIds: List<Long> = emptyList(),
    onSaveWithTags: (title: String, content: String, isPinned: Boolean, tagIds: List<Long>) -> Unit = { t, c, p, _ ->
        onSave(t, c, p)
    },
    onCreateTag: (String) -> Tag = { Tag(name = it) },
    onDeleteTag: (Long) -> Unit = {},
    onAutoSave: (title: String, content: String, isPinned: Boolean, tagIds: List<Long>) -> Unit = { _, _, _, _ -> }
) {
    var title by remember { mutableStateOf("") }
    // TextFieldValue tracks cursor / selection position so we can scroll to it.
    var contentValue by remember { mutableStateOf(TextFieldValue("")) }
    var isPinned by remember { mutableStateOf(false) }
    var selectedTagIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var isTagDialogOpen by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Used to scroll the content field's cursor into the visible area when the
    // keyboard appears or while the user types anywhere in a long note.
    val contentBringIntoView = remember { BringIntoViewRequester() }
    var contentLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var contentFocused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // How much clear space we keep between the caret and the top edge of the
    // keyboard. Asking the scroll container for a rect that extends past the
    // caret is what pushes the cursor line up instead of parking it on the
    // keyboard's edge.
    val density = LocalDensity.current
    val cursorSlack = with(density) { 96.dp.toPx() }
    val imeBottom = WindowInsets.ime.getBottom(density)

    // Scroll so that the cursor line is visible inside the parent scroll container,
    // with a comfortable gap below it.
    fun scrollToCursor() {
        scope.launch {
            val layout = contentLayoutResult ?: return@launch
            val cursorPos = contentValue.selection.end
                .coerceIn(0, layout.layoutInput.text.length)
            val caret = layout.getCursorRect(cursorPos)
            val target = caret.copy(bottom = caret.bottom + cursorSlack)
            try {
                contentBringIntoView.bringIntoView(target)
            } catch (_: Exception) {
                contentBringIntoView.bringIntoView()
            }
        }
    }

    // Tapping a line moves the caret first and only then does the keyboard animate
    // in and shrink the window, so the scroll has to run again once the IME inset
    // has settled - otherwise the caret stays hidden until the first keystroke.
    LaunchedEffect(imeBottom) {
        if (imeBottom <= 0 || !contentFocused) return@LaunchedEffect
        delay(60)
        scrollToCursor()
        delay(220)
        scrollToCursor()
    }

    // sessionNoteId: the ID of the note loaded at the start of this editing session.
    // We use this to distinguish "auto-save just assigned an ID to a brand-new note"
    // (should NOT reload) from "user opened a different note" (should reload).
    var sessionNoteId by remember { mutableStateOf<Long?>(null) }

    // Primary load: fires once when the editor transitions from closed → open,
    // and also fires if the editor is closed while the composable stays alive.
    // Using LaunchedEffect (not in-composition mutation) keeps this legal in Compose.
    LaunchedEffect(isOpen) {
        if (isOpen) {
            title = if (noteToEdit?.title == "Untitled") "" else noteToEdit?.title ?: ""
            contentValue = TextFieldValue(noteToEdit?.content ?: "")
            isPinned = noteToEdit?.isPinned ?: false
            selectedTagIds = initialSelectedTagIds
            isTagDialogOpen = false
            showDeleteDialog = false
            sessionNoteId = noteToEdit?.id
        } else {
            sessionNoteId = null
        }
    }

    // Secondary load: handles two cases while the editor is already open —
    //   1. User switches to a genuinely different note → reload everything.
    //   2. Auto-save just persisted a brand-new note and assigned it a DB ID →
    //      record the new ID so we don't reload on the next recomposition,
    //      but do NOT reset the user's in-progress text.
    LaunchedEffect(noteToEdit?.id) {
        if (!isOpen) return@LaunchedEffect
        val newId = noteToEdit?.id
        when {
            // Different note selected while editor is open
            newId != null && sessionNoteId != null && newId != sessionNoteId -> {
                title = if (noteToEdit?.title == "Untitled") "" else noteToEdit?.title ?: ""
                contentValue = TextFieldValue(noteToEdit?.content ?: "")
                isPinned = noteToEdit?.isPinned ?: false
                selectedTagIds = initialSelectedTagIds
                isTagDialogOpen = false
                showDeleteDialog = false
                sessionNoteId = newId
            }
            // Auto-save just assigned an ID to a previously-unsaved (new) note
            newId != null && sessionNoteId == null -> {
                sessionNoteId = newId
            }
        }
    }

    // Keep tag selection in sync when a tag is deleted from outside the editor.
    // Only updates selectedTagIds — does not touch title / content / isPinned.
    LaunchedEffect(initialSelectedTagIds) {
        if (isOpen) selectedTagIds = initialSelectedTagIds
    }

    // Auto-save every 10 seconds while the editor is open
    LaunchedEffect(isOpen) {
        if (!isOpen) return@LaunchedEffect
        while (true) {
            delay(10_000L)
            val trimmedTitle = title.trim()
            val trimmedContent = contentValue.text.trim()
            if (trimmedTitle.isNotEmpty() || trimmedContent.isNotEmpty()) {
                onAutoSave(title, contentValue.text, isPinned, selectedTagIds)
            }
        }
    }

    // Leaving the editor does not save: the 10 second auto-save above is the
    // only safety net, so dismissing never writes on its own.
    BackHandler(enabled = isOpen) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = isOpen,
        enter = fadeIn(animationSpec = tween(220)) +
                slideInVertically(
                    initialOffsetY = { (it * 0.05f).toInt() },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f)
                ) +
                scaleIn(
                    initialScale = 0.97f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f)
                ),
        exit = fadeOut(animationSpec = tween(180)) +
               slideOutVertically(
                   targetOffsetY = { (it * 0.04f).toInt() },
                   animationSpec = tween(180)
               ) +
               scaleOut(
                   targetScale = 0.97f,
                   animationSpec = tween(180)
               )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            color = WarmBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
            ) {
                // Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("note_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = CharcoalPrimary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Trash can delete icon - asks for confirmation first
                        if (noteToEdit != null) {
                            IconButton(
                                onClick = { showDeleteDialog = true },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("note_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete note",
                                    tint = CharcoalSecondary
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        // Tag icon button beside trash can
                        val hasTags = selectedTagIds.isNotEmpty()
                        IconButton(
                            onClick = { isTagDialogOpen = true },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("note_tag_button")
                        ) {
                            Icon(
                                imageVector = if (hasTags) Icons.Filled.Label else Icons.Outlined.Label,
                                contentDescription = if (hasTags) "Tags (${selectedTagIds.size})" else "Add tags",
                                tint = if (hasTags) AmberAccent else CharcoalSecondary
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Pin icon
                        IconButton(
                            onClick = { isPinned = !isPinned },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("note_pin_button")
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (isPinned) "Unpin note" else "Pin note",
                                tint = if (isPinned) AmberAccent else CharcoalSecondary
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Save button - preserved position, spacing and interaction
                        Button(
                            onClick = { onSaveWithTags(title, contentValue.text, isPinned, selectedTagIds) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("note_save_button")
                        ) {
                            Text(
                                text = "Save",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                // Everything under the toolbar scrolls as one page, so a long note
                // can always be scrolled instead of stopping at the last visible line.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Date & Metadata info
                    val dateText = if (noteToEdit != null) {
                        DateUtils.formatNoteDate(noteToEdit.updatedAt)
                    } else {
                        "New thought"
                    }

                    Text(
                        text = dateText,
                        fontSize = 12.sp,
                        color = CharcoalTertiary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )

                    // Tag chips in note editor
                    val currentTags = availableTags.filter { selectedTagIds.contains(it.id) }
                    if (currentTags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            currentTags.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AmberAccent.copy(alpha = 0.15f))
                                        .clickable { isTagDialogOpen = true }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("note_tag_chip_${tag.id}")
                                ) {
                                    Text(
                                        text = "#${tag.name}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = AmberAccent
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Title input
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = {
                            Text(
                                text = "Title",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = CharcoalTertiary
                            )
                        },
                        textStyle = TextStyle(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = CharcoalPrimary
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input")
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        thickness = 0.8.dp,
                        color = DividerColor.copy(alpha = 0.5f)
                    )

                    // Content input grows with the text instead of scrolling inside
                    // its own box, so the page keeps scrolling however long the note.
                    // BasicTextField (not OutlinedTextField) is required here: only it
                    // exposes onTextLayout, which is what lets us compute the cursor
                    // row and ask the parent scroll container to keep it above the
                    // software keyboard. Styling is transparent either way.
                    BasicTextField(
                        value = contentValue,
                        onValueChange = { newValue ->
                            contentValue = newValue
                            scrollToCursor()
                        },
                        onTextLayout = { contentLayoutResult = it },
                        textStyle = TextStyle(
                            fontSize = 16.sp,
                            lineHeight = 26.sp,
                            color = CharcoalPrimary
                        ),
                        cursorBrush = SolidColor(AmberAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .bringIntoViewRequester(contentBringIntoView)
                            .onFocusChanged {
                                contentFocused = it.isFocused
                                if (it.isFocused) scrollToCursor()
                            }
                            .testTag("note_content_input"),
                        decorationBox = { innerTextField ->
                            Box {
                                if (contentValue.text.isEmpty()) {
                                    Text(
                                        text = "Write your thought...",
                                        fontSize = 16.sp,
                                        lineHeight = 26.sp,
                                        color = CharcoalTertiary
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )

                    // Extra room at the end: about half a screen of scroll, so the
                    // last lines can be lifted above the keyboard while typing.
                    Spacer(modifier = Modifier.height(280.dp))
                }
            }
        }

        // Tag Selector Dialog
        TagSelectorDialog(
            isOpen = isTagDialogOpen,
            availableTags = availableTags,
            initialSelectedTagIds = selectedTagIds,
            onConfirm = { updatedTagIds -> selectedTagIds = updatedTagIds },
            onDismiss = { isTagDialogOpen = false },
            onCreateTag = onCreateTag,
            onDeleteTag = onDeleteTag
        )

        // Deleting a note is irreversible, so it always goes through this prompt.
        val noteBeingEdited = noteToEdit
        if (showDeleteDialog && noteBeingEdited != null) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = {
                    Text(
                        text = "Delete this note?",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalPrimary
                    )
                },
                text = {
                    Text(
                        text = "This fragment will be permanently removed. This cannot be undone.",
                        fontSize = 13.sp,
                        color = CharcoalSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteDialog = false
                            onDelete(noteBeingEdited)
                        },
                        modifier = Modifier.testTag("note_delete_confirm")
                    ) {
                        Text(
                            text = "Delete",
                            color = Color(0xFFB3261E),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDeleteDialog = false },
                        modifier = Modifier.testTag("note_delete_cancel")
                    ) {
                        Text(text = "Cancel", color = CharcoalSecondary)
                    }
                },
                containerColor = WarmBackground
            )
        }
    }
}
