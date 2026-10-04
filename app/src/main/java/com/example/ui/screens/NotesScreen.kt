package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Note
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.WarmBackground
import com.example.util.DateUtils
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun NotesScreen(
    notes: List<Note>,
    onNoteClick: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit = {},
    onReorderNotes: (List<Note>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val pinnedNotes = remember(notes) { notes.filter { it.isPinned } }
    val otherNotes = remember(notes) { notes.filter { !it.isPinned } }

    var localPinnedNotes by remember { mutableStateOf(pinnedNotes) }
    var localOtherNotes by remember { mutableStateOf(otherNotes) }
    val lazyListState = rememberLazyListState()

    val reorderableLazyListState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromPinnedIndex = localPinnedNotes.indexOfFirst { it.id == from.key }
        val toPinnedIndex = localPinnedNotes.indexOfFirst { it.id == to.key }
        if (fromPinnedIndex != -1 && toPinnedIndex != -1 && fromPinnedIndex != toPinnedIndex) {
            localPinnedNotes = localPinnedNotes.toMutableList().apply {
                add(toPinnedIndex, removeAt(fromPinnedIndex))
            }
            return@rememberReorderableLazyListState
        }

        val fromOtherIndex = localOtherNotes.indexOfFirst { it.id == from.key }
        val toOtherIndex = localOtherNotes.indexOfFirst { it.id == to.key }
        if (fromOtherIndex != -1 && toOtherIndex != -1 && fromOtherIndex != toOtherIndex) {
            localOtherNotes = localOtherNotes.toMutableList().apply {
                add(toOtherIndex, removeAt(fromOtherIndex))
            }
            return@rememberReorderableLazyListState
        }
    }

    LaunchedEffect(notes) {
        if (!reorderableLazyListState.isAnyItemDragging) {
            localPinnedNotes = notes.filter { it.isPinned }
            localOtherNotes = notes.filter { !it.isPinned }
        }
    }

    val handleTogglePin: (Note) -> Unit = { note ->
        if (!note.isPinned) {
            val target = note.copy(isPinned = true)
            localPinnedNotes = listOf(target) + localPinnedNotes.filter { it.id != note.id }
            localOtherNotes = localOtherNotes.filter { it.id != note.id }
        } else {
            val target = note.copy(isPinned = false)
            localPinnedNotes = localPinnedNotes.filter { it.id != note.id }
            localOtherNotes = listOf(target) + localOtherNotes.filter { it.id != note.id }
        }
        onTogglePin(note)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WarmBackground)
    ) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 28.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item(key = "notes_header") {
                Column(modifier = Modifier.padding(bottom = 12.dp)) {
                    Text(
                        text = "Notes",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalPrimary,
                        letterSpacing = (-0.6).sp,
                        modifier = Modifier.testTag("notes_page_title")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (notes.isEmpty()) "Quiet personal space" else "${notes.size} ${if (notes.size == 1) "fragment" else "fragments"}",
                        fontSize = 14.sp,
                        color = CharcoalSecondary,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            // Empty state
            if (notes.isEmpty()) {
                item(key = "notes_empty") {
                    EmptyNotesView()
                }
            } else {
                // Pinned section
                if (localPinnedNotes.isNotEmpty()) {
                    item(key = "section_pinned_header") {
                        Text(
                            text = "Pinned",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CharcoalSecondary,
                            letterSpacing = 0.2.sp,
                            modifier = Modifier
                                .padding(top = 4.dp, bottom = 2.dp)
                                .testTag("section_pinned_header")
                        )
                    }

                    items(localPinnedNotes, key = { it.id }) { note ->
                        ReorderableItem(
                            state = reorderableLazyListState,
                            key = note.id
                        ) { isDragging ->
                            val haptic = LocalHapticFeedback.current
                            val interactionSource = remember { MutableInteractionSource() }
                            val handleModifier = Modifier.longPressDraggableHandle(
                                interactionSource = interactionSource,
                                onDragStarted = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragStopped = {
                                    onReorderNotes(localPinnedNotes + localOtherNotes)
                                }
                            )

                            NoteCardItem(
                                note = note,
                                isDragging = isDragging,
                                interactionSource = interactionSource,
                                handleModifier = handleModifier,
                                onNoteClick = onNoteClick,
                                onTogglePin = handleTogglePin
                            )
                        }
                    }
                }

                // Other Notes section
                if (localOtherNotes.isNotEmpty()) {
                    if (localPinnedNotes.isNotEmpty()) {
                        item(key = "section_other_notes_header") {
                            Text(
                                text = "Other Notes",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CharcoalSecondary,
                                letterSpacing = 0.2.sp,
                                modifier = Modifier
                                    .padding(top = 8.dp, bottom = 2.dp)
                                    .testTag("section_other_notes_header")
                            )
                        }
                    }

                    items(localOtherNotes, key = { it.id }) { note ->
                        ReorderableItem(
                            state = reorderableLazyListState,
                            key = note.id
                        ) { isDragging ->
                            val haptic = LocalHapticFeedback.current
                            val interactionSource = remember { MutableInteractionSource() }
                            val handleModifier = Modifier.longPressDraggableHandle(
                                interactionSource = interactionSource,
                                onDragStarted = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragStopped = {
                                    onReorderNotes(localPinnedNotes + localOtherNotes)
                                }
                            )

                            NoteCardItem(
                                note = note,
                                isDragging = isDragging,
                                interactionSource = interactionSource,
                                handleModifier = handleModifier,
                                onNoteClick = onNoteClick,
                                onTogglePin = handleTogglePin
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteCardItem(
    note: Note,
    isDragging: Boolean,
    interactionSource: MutableInteractionSource,
    handleModifier: Modifier,
    onNoteClick: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    modifier: Modifier = Modifier
) {
    val elevation by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 0.dp,
        animationSpec = tween(120),
        label = "elevation"
    )
    val scale by animateFloatAsState(
        targetValue = if (isDragging) 1.025f else 1f,
        animationSpec = tween(120),
        label = "scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = elevation.toPx()
                shape = RoundedCornerShape(18.dp)
                clip = false
            }
            .clip(RoundedCornerShape(18.dp))
            .background(CardWhite)
            .border(
                width = if (isDragging) 1.5.dp else 1.dp,
                color = if (isDragging) AmberAccent.copy(alpha = 0.75f) else CardBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .then(handleModifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onNoteClick(note) }
            )
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag("note_card_${note.id}")
    ) {
        NoteCardContent(note = note, onTogglePin = onTogglePin)
    }
}

@Composable
private fun NoteCardContent(
    note: Note,
    onTogglePin: (Note) -> Unit
) {
    val hasTitle = note.title.isNotBlank() && note.title != "Untitled"

    Column {
        if (hasTitle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = note.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("note_title_${note.id}")
                )

                IconButton(
                    onClick = { onTogglePin(note) },
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("pin_note_${note.id}")
                ) {
                    Icon(
                        imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (note.isPinned) "Unpin" else "Pin",
                        tint = if (note.isPinned) AmberAccent else CharcoalTertiary.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (note.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = note.content,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = CharcoalSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("note_content_${note.id}")
                )
            }
        } else {
            // Untitled Note
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                if (note.content.isNotBlank()) {
                    Text(
                        text = note.content,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Normal,
                        color = CharcoalPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 2.dp)
                            .testTag("note_content_${note.id}")
                    )
                } else {
                    Text(
                        text = "Empty Note",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        color = CharcoalTertiary,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 2.dp)
                            .testTag("note_empty_placeholder_${note.id}")
                    )
                }

                IconButton(
                    onClick = { onTogglePin(note) },
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("pin_note_${note.id}")
                ) {
                    Icon(
                        imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (note.isPinned) "Unpin" else "Pin",
                        tint = if (note.isPinned) AmberAccent else CharcoalTertiary.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = DateUtils.formatNoteDate(note.updatedAt),
            fontSize = 12.sp,
            color = CharcoalTertiary,
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
private fun EmptyNotesView() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "No fragments yet",
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = CharcoalPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Long-press Notes below to capture your first thought.",
            fontSize = 14.sp,
            color = CharcoalSecondary
        )
    }
}
