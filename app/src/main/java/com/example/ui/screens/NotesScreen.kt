package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.Note
import com.example.data.Tag
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.WarmBackground
import com.example.util.DateUtils
import com.example.util.FolderOrderStore
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(
    notes: List<Note>,
    onNoteClick: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit = {},
    onReorderNotes: (List<Note>) -> Unit = {},
    onAddNote: (List<Long>?) -> Unit = {},
    onReorderTags: (List<Tag>) -> Unit = {},
    onRenameTag: (Long, String) -> Unit = { _, _ -> },
    onActiveTagChange: (Long?) -> Unit = {},
    // View state is hoisted into the ViewModel (and the list state into the
    // activity): this screen is disposed on every tab switch, so anything it
    // remembers locally - saveable included - is lost. These restore the same
    // page when the tab returns. Defaults keep previews and tests usable.
    viewMode: String = "all",
    onViewModeChange: (String) -> Unit = {},
    selectedTagId: Long? = null,
    onSelectedTagIdChange: (Long?) -> Unit = {},
    isGlobalSearching: Boolean = false,
    onGlobalSearchingChange: (Boolean) -> Unit = {},
    globalSearchQuery: String = "",
    onGlobalSearchQueryChange: (String) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    noteEditorOpen: Boolean = false,
    tags: List<Tag> = emptyList(),
    noteTagsMap: Map<Long, List<Tag>> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAboutDialog by remember { mutableStateOf(false) }

    // Inline rename of the tag shown in the detail header (long-press its title).
    // Only the tag row changes: notes reference it by id, so every card chip and
    // folder label refreshes from the tags flow.
    var isRenamingTag by remember { mutableStateOf(false) }
    var tagRenameDraft by remember { mutableStateOf("") }
    val tagRenameFocusRequester = remember { FocusRequester() }

    fun commitTagRename() {
        val targetId = selectedTagId ?: return
        val currentName = tags.firstOrNull { it.id == targetId }?.name ?: return
        val trimmed = tagRenameDraft.trim()
        if (trimmed.isEmpty() || trimmed == currentName) {
            isRenamingTag = false
            return
        }
        if (tags.any { it.id != targetId && it.name.equals(trimmed, ignoreCase = true) }) {
            Toast.makeText(context, "已存在同名标签", Toast.LENGTH_SHORT).show()
            return
        }
        onRenameTag(targetId, trimmed)
        isRenamingTag = false
    }

    // Global search is triggered by long-pressing the "Notes" title; its flag
    // and query live in the ViewModel with the rest of the view state.
    val globalSearchFocusRequester = remember { FocusRequester() }
    val haptic = LocalHapticFeedback.current

    BackHandler(enabled = !noteEditorOpen && isGlobalSearching) {
        onGlobalSearchingChange(false)
        onGlobalSearchQueryChange("")
    }

    LaunchedEffect(isGlobalSearching) {
        if (isGlobalSearching) {
            delay(120L)
            globalSearchFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(isRenamingTag) {
        if (isRenamingTag) {
            delay(80L)
            tagRenameFocusRequester.requestFocus()
        }
    }

    val searchFilteredNotes = remember(notes, noteTagsMap, globalSearchQuery) {
        if (globalSearchQuery.isBlank()) {
            notes
        } else {
            val q = globalSearchQuery.trim()
            notes.filter { note ->
                note.title.contains(q, ignoreCase = true) ||
                note.content.contains(q, ignoreCase = true) ||
                (noteTagsMap[note.id] ?: emptyList()).any { tag -> tag.name.contains(q, ignoreCase = true) }
            }
        }
    }

    // Which tag the notes list is currently filtered by, so a note created from
    // inside a tag folder arrives there already tagged. -1L (Untagged) means no tag.
    // Kept while the Notes tab is not showing: leaving the tab does not clear the
    // filter, so returning lands in the same folder and notes created from there
    // still get the tag.
    LaunchedEffect(selectedTagId) {
        onActiveTagChange(selectedTagId?.takeIf { it != -1L })
    }

    // Back inside the tag browser walks one level up instead of leaving the app:
    // tag detail -> tag folders -> the full note stream. While the note editor is
    // open its own handler owns the back gesture, even from a tag folder.
    BackHandler(enabled = !noteEditorOpen && !isGlobalSearching && (viewMode == "tags" || selectedTagId != null)) {
        if (isRenamingTag) {
            isRenamingTag = false
        } else if (selectedTagId != null) {
            onSelectedTagIdChange(null)
        } else {
            onViewModeChange("all")
        }
    }

    val pinnedNotes = remember(notes) { notes.filter { it.isPinned } }
    val otherNotes = remember(notes) { notes.filter { !it.isPinned } }

    var localPinnedNotes by remember { mutableStateOf(pinnedNotes) }
    var localOtherNotes by remember { mutableStateOf(otherNotes) }
    // The list state is owned above the tab transition (passed in), so the
    // scroll position survives switching tabs and back.
    val lazyListState = listState

    // Filtered notes for tag detail view
    val filteredNotes = remember(notes, noteTagsMap, selectedTagId) {
        when (selectedTagId) {
            null -> emptyList()
            -1L -> notes.filter { (noteTagsMap[it.id] ?: emptyList()).isEmpty() }
            else -> notes.filter { (noteTagsMap[it.id] ?: emptyList()).any { tag -> tag.id == selectedTagId } }
        }
    }
    val filteredPinned = remember(filteredNotes) { filteredNotes.filter { it.isPinned } }
    val filteredOther = remember(filteredNotes) { filteredNotes.filter { !it.isPinned } }

    // The tag detail view keeps its own copies so a card follows the finger before
    // the database round-trip lands, exactly like the main stream does. Keyed on
    // the open tag so switching folders never flashes the previous folder's notes.
    var localFilteredPinned by remember(selectedTagId) { mutableStateOf(filteredPinned) }
    var localFilteredOther by remember(selectedTagId) { mutableStateOf(filteredOther) }

    // The tag folder list, "Untagged" included, so it can be dragged like a tag.
    var untaggedSlot by remember { mutableStateOf(FolderOrderStore.untaggedIndex(context)) }
    var localFolders by remember { mutableStateOf(buildFolderEntries(tags, untaggedSlot)) }

    // The reorder callback below is remembered once, so it has to read the latest
    // note list through a state holder instead of capturing the first value.
    val currentNotes by rememberUpdatedState(notes)

    val reorderableLazyListState = rememberReorderableLazyListState(lazyListState) { from, to ->
        // Drag inside the tag folder list: reorder the folders themselves.
        if (viewMode == "tags" && selectedTagId == null) {
            val fromFolderIndex = localFolders.indexOfFirst { it.key == from.key }
            val toFolderIndex = localFolders.indexOfFirst { it.key == to.key }
            if (fromFolderIndex != -1 && toFolderIndex != -1 && fromFolderIndex != toFolderIndex) {
                localFolders = localFolders.toMutableList().apply {
                    add(toFolderIndex, removeAt(fromFolderIndex))
                }
            }
            return@rememberReorderableLazyListState
        }

        if (viewMode == "tags" && selectedTagId != null) {
            val fromFilteredPinned = localFilteredPinned.indexOfFirst { it.id == from.key }
            val toFilteredPinned = localFilteredPinned.indexOfFirst { it.id == to.key }
            if (fromFilteredPinned != -1 && toFilteredPinned != -1 && fromFilteredPinned != toFilteredPinned) {
                localFilteredPinned = localFilteredPinned.toMutableList().apply {
                    add(toFilteredPinned, removeAt(fromFilteredPinned))
                }
                return@rememberReorderableLazyListState
            }

            val fromFilteredOther = localFilteredOther.indexOfFirst { it.id == from.key }
            val toFilteredOther = localFilteredOther.indexOfFirst { it.id == to.key }
            if (fromFilteredOther != -1 && toFilteredOther != -1 && fromFilteredOther != toFilteredOther) {
                localFilteredOther = localFilteredOther.toMutableList().apply {
                    add(toFilteredOther, removeAt(fromFilteredOther))
                }
            }
            return@rememberReorderableLazyListState
        }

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

    LaunchedEffect(filteredPinned, filteredOther) {
        if (!reorderableLazyListState.isAnyItemDragging) {
            localFilteredPinned = filteredPinned
            localFilteredOther = filteredOther
        }
    }

    // Rebuild the folder list when the tags change (a drag persisted, a tag was
    // added/renamed). The slot is read through a state holder so dropping the
    // Untagged card does not trigger a rebuild from the not-yet-updated tag order.
    val currentUntaggedSlot by rememberUpdatedState(untaggedSlot)
    LaunchedEffect(tags) {
        if (!reorderableLazyListState.isAnyItemDragging) {
            localFolders = buildFolderEntries(tags, currentUntaggedSlot)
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
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (isGlobalSearching && globalSearchQuery.isEmpty()) {
                    onGlobalSearchingChange(false)
                }
            }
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
            // Header with title and top-right action buttons
            item(key = "notes_header") {
                AnimatedContent(
                    targetState = isGlobalSearching,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(200))
                    },
                    label = "global_search_header_anim"
                ) { searching ->
                    if (searching) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CardWhite,
                            border = BorderStroke(1.dp, if (globalSearchQuery.isNotEmpty()) AmberAccent else CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("global_search_input_container")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = AmberAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                BasicTextField(
                                    value = globalSearchQuery,
                                    onValueChange = { onGlobalSearchQueryChange(it) },
                                    textStyle = TextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = CharcoalPrimary
                                    ),
                                    singleLine = true,
                                    decorationBox = { innerTextField ->
                                        if (globalSearchQuery.isEmpty()) {
                                            Text(
                                                text = "Search fragments...",
                                                fontSize = 15.sp,
                                                color = CharcoalTertiary
                                            )
                                        }
                                        innerTextField()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(globalSearchFocusRequester)
                                )
                                IconButton(
                                    onClick = {
                                        if (globalSearchQuery.isNotEmpty()) {
                                            onGlobalSearchQueryChange("")
                                        } else {
                                            onGlobalSearchingChange(false)
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Exit search",
                                        tint = CharcoalTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                if (viewMode == "tags" && selectedTagId != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clickable { onSelectedTagIdChange(null) }
                                            .padding(vertical = 4.dp)
                                            .testTag("tag_detail_back_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back to tags",
                                            tint = CharcoalSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Back to tags",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CharcoalSecondary
                                        )
                                    }
                                    val tagTitleInteraction = remember { MutableInteractionSource() }
                                    val isTagTitlePressed by tagTitleInteraction.collectIsPressedAsState()
                                    val tagTitleScale by animateFloatAsState(
                                        targetValue = if (isTagTitlePressed) 0.96f else 1f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "tag_title_scale"
                                    )
                                    val tagTitleName = tags.firstOrNull { it.id == selectedTagId }?.name ?: "Tag"
                                    AnimatedContent(
                                        targetState = isRenamingTag,
                                        transitionSpec = {
                                            fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                                        },
                                        label = "tag_title_rename_anim"
                                    ) { renaming ->
                                        if (renaming && selectedTagId != -1L) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "#",
                                                    fontSize = 34.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CharcoalPrimary,
                                                    letterSpacing = (-0.6).sp
                                                )
                                                BasicTextField(
                                                    value = tagRenameDraft,
                                                    onValueChange = { tagRenameDraft = it },
                                                    singleLine = true,
                                                    textStyle = TextStyle(
                                                        fontSize = 34.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = CharcoalPrimary,
                                                        letterSpacing = (-0.6).sp
                                                    ),
                                                    cursorBrush = SolidColor(AmberAccent),
                                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                                    keyboardActions = KeyboardActions(onDone = { commitTagRename() }),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .focusRequester(tagRenameFocusRequester)
                                                        .testTag("tag_rename_input")
                                                )
                                                IconButton(
                                                    onClick = { commitTagRename() },
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .testTag("tag_rename_confirm")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Save tag name",
                                                        tint = AmberAccent,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { isRenamingTag = false },
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .testTag("tag_rename_cancel")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Cancel rename",
                                                        tint = CharcoalSecondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = if (selectedTagId == -1L) "Untagged" else "#$tagTitleName",
                                                fontSize = 34.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CharcoalPrimary,
                                                letterSpacing = (-0.6).sp,
                                                modifier = Modifier
                                                    .graphicsLayer {
                                                        scaleX = tagTitleScale
                                                        scaleY = tagTitleScale
                                                    }
                                                    .combinedClickable(
                                                        interactionSource = tagTitleInteraction,
                                                        indication = null,
                                                        onClick = { },
                                                        onLongClick = {
                                                            if (selectedTagId != -1L) {
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                tagRenameDraft = tagTitleName
                                                                isRenamingTag = true
                                                            }
                                                        }
                                                    )
                                                    .testTag("notes_page_title")
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val count = filteredNotes.size
                                    Text(
                                        text = if (count == 0) "No fragments in this tag" else "$count ${if (count == 1) "fragment" else "fragments"}",
                                        fontSize = 14.sp,
                                        color = CharcoalSecondary,
                                        fontWeight = FontWeight.Normal
                                    )
                                } else {
                                    val titleInteractionSource = remember { MutableInteractionSource() }
                                    val isTitlePressed by titleInteractionSource.collectIsPressedAsState()
                                    val titleScale by animateFloatAsState(
                                        targetValue = if (isTitlePressed) 0.95f else 1f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "notes_title_scale"
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = titleScale
                                                scaleY = titleScale
                                            }
                                            .combinedClickable(
                                                interactionSource = titleInteractionSource,
                                                indication = null,
                                                onClick = { },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onGlobalSearchingChange(true)
                                                }
                                            )
                                    ) {
                                        Text(
                                            text = "Notes",
                                            fontSize = 34.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CharcoalPrimary,
                                            letterSpacing = (-0.6).sp,
                                            modifier = Modifier.testTag("notes_page_title")
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        // The calligraphy mark itself, no frame around it:
                                        // tap to read the version and the author.
                                        Icon(
                                            painter = painterResource(R.drawable.ic_fragment_glyph),
                                            contentDescription = "About Fragment",
                                            tint = CharcoalPrimary,
                                            modifier = Modifier
                                                .size(width = 26.dp, height = 28.dp)
                                                .clickable { showAboutDialog = true }
                                                .testTag("about_button")
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (viewMode == "tags") {
                                            "${tags.size} ${if (tags.size == 1) "tag" else "tags"}"
                                        } else if (notes.isEmpty()) {
                                            "Quiet personal space"
                                        } else {
                                            "${notes.size} ${if (notes.size == 1) "fragment" else "fragments"}"
                                        },
                                        fontSize = 14.sp,
                                        color = CharcoalSecondary,
                                        fontWeight = FontWeight.Normal
                                    )
                                }
                            }

                            // Top right: a single note icon that flips the list between the
                            // note stream and the tag folders. No box, no label - the tint
                            // carries the state (amber while the tag folders are showing).
                            IconButton(
                                onClick = {
                                    onViewModeChange(if (viewMode == "tags") "all" else "tags")
                                    onSelectedTagIdChange(null)
                                },
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(40.dp)
                                    .testTag("toggle_tag_view_button")
                            ) {
                                Icon(
                                    imageVector = if (viewMode == "tags") {
                                        Icons.Filled.Description
                                    } else {
                                        Icons.Outlined.Description
                                    },
                                    contentDescription = if (viewMode == "tags") "Show all notes" else "Browse notes by tag",
                                    tint = if (viewMode == "tags") AmberAccent else CharcoalPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            // VIEW MODE 0: Global Search Results
            if (isGlobalSearching) {
                if (globalSearchQuery.isNotBlank() && searchFilteredNotes.isEmpty()) {
                    item(key = "search_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 80.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "No matching fragments",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = CharcoalPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No notes matched \"$globalSearchQuery\"",
                                fontSize = 14.sp,
                                color = CharcoalSecondary
                            )
                        }
                    }
                } else {
                    items(searchFilteredNotes, key = { "search_${it.id}" }) { note ->
                        NoteCardItem(
                            note = note,
                            noteTags = noteTagsMap[note.id] ?: emptyList(),
                            isDragging = false,
                            interactionSource = remember { MutableInteractionSource() },
                            handleModifier = Modifier,
                            onNoteClick = onNoteClick,
                            onTogglePin = handleTogglePin,
                            searchHighlightQuery = globalSearchQuery
                        )
                    }
                }
            } else if (viewMode == "all") {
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
                                    noteTags = noteTagsMap[note.id] ?: emptyList(),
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
                                    noteTags = noteTagsMap[note.id] ?: emptyList(),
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

            // VIEW MODE 2: Tag Category List (selectedTagId == null)
            if (viewMode == "tags" && selectedTagId == null) {
                val untaggedCount = notes.count { (noteTagsMap[it.id] ?: emptyList()).isEmpty() }

                // Folders are draggable as one list, "Untagged" included.
                items(localFolders, key = { it.key }) { folder ->
                    ReorderableItem(
                        state = reorderableLazyListState,
                        key = folder.key
                    ) { _ ->
                        val haptic = LocalHapticFeedback.current
                        val interactionSource = remember { MutableInteractionSource() }
                        val handleModifier = Modifier.longPressDraggableHandle(
                            interactionSource = interactionSource,
                            onDragStarted = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragStopped = {
                                val slot = localFolders.indexOfFirst { it is FolderEntry.Untagged }
                                if (slot >= 0) {
                                    untaggedSlot = slot
                                    FolderOrderStore.setUntaggedIndex(context, slot)
                                }
                                onReorderTags(
                                    localFolders.mapNotNull { (it as? FolderEntry.Tagged)?.tag }
                                )
                            }
                        )

                        when (folder) {
                            is FolderEntry.Untagged -> TagCategoryCard(
                                title = "Untagged",
                                count = untaggedCount,
                                isUntagged = true,
                                onClick = { onSelectedTagIdChange(-1L) },
                                modifier = handleModifier
                            )

                            is FolderEntry.Tagged -> {
                                val tag = folder.tag
                                val tagCount = notes.count {
                                    (noteTagsMap[it.id] ?: emptyList()).any { t -> t.id == tag.id }
                                }
                                TagCategoryCard(
                                    title = tag.name,
                                    count = tagCount,
                                    isUntagged = false,
                                    onClick = { onSelectedTagIdChange(tag.id) },
                                    modifier = handleModifier
                                )
                            }
                        }
                    }
                }
            }

            // VIEW MODE 3: Tag Detail View (selectedTagId != null)
            if (viewMode == "tags" && selectedTagId != null) {
                if (filteredNotes.isEmpty()) {
                    item(key = "tag_notes_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "No fragments in this tag yet",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = CharcoalPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Long-press the Notes tab to capture a note under this tag.",
                                fontSize = 13.sp,
                                color = CharcoalSecondary
                            )
                        }
                    }
                } else {
                    if (localFilteredPinned.isNotEmpty()) {
                        item(key = "tag_filtered_pinned_header") {
                            Text(
                                text = "Pinned",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CharcoalSecondary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(localFilteredPinned, key = { it.id }) { note ->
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
                                        onReorderNotes(
                                            mergeTagOrder(currentNotes, localFilteredPinned + localFilteredOther)
                                        )
                                    }
                                )

                                NoteCardItem(
                                    note = note,
                                    noteTags = noteTagsMap[note.id] ?: emptyList(),
                                    isDragging = isDragging,
                                    interactionSource = interactionSource,
                                    handleModifier = handleModifier,
                                    onNoteClick = onNoteClick,
                                    onTogglePin = handleTogglePin
                                )
                            }
                        }
                    }

                    if (localFilteredOther.isNotEmpty()) {
                        if (localFilteredPinned.isNotEmpty()) {
                            item(key = "tag_filtered_other_header") {
                                Text(
                                    text = "Other Notes",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CharcoalSecondary,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                )
                            }
                        }
                        items(localFilteredOther, key = { it.id }) { note ->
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
                                        onReorderNotes(
                                            mergeTagOrder(currentNotes, localFilteredPinned + localFilteredOther)
                                        )
                                    }
                                )

                                NoteCardItem(
                                    note = note,
                                    noteTags = noteTagsMap[note.id] ?: emptyList(),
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

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }
}

/** A row in the tag folder list: either a real tag or the synthetic "Untagged". */
private sealed interface FolderEntry {
    val key: Any

    object Untagged : FolderEntry {
        override val key: Any get() = "folder_untagged"
    }

    data class Tagged(val tag: Tag) : FolderEntry {
        override val key: Any get() = tag.id
    }
}

/** Places "Untagged" at [untaggedSlot] among the tags. */
private fun buildFolderEntries(tags: List<Tag>, untaggedSlot: Int): List<FolderEntry> {
    val slot = untaggedSlot.coerceIn(0, tags.size)
    val entries = ArrayList<FolderEntry>(tags.size + 1)
    for (index in 0..tags.size) {
        if (index == slot) entries.add(FolderEntry.Untagged)
        if (index < tags.size) entries.add(FolderEntry.Tagged(tags[index]))
    }
    return entries
}

/**
 * Re-seats a reordered subset (one tag folder) back into the global note order,
 * leaving every note outside the subset at the position it already had.
 *
 * [com.example.data.FragmentsRepository.updateNotesOrder] re-indexes exactly the
 * list it receives, so handing it only the tag's notes would make the rest of the
 * notebook collide with them; merging first keeps the global ordering intact.
 */
private fun mergeTagOrder(global: List<Note>, reorderedSubset: List<Note>): List<Note> {
    if (global.isEmpty() || reorderedSubset.isEmpty()) return global

    val subsetIds = reorderedSubset.mapTo(HashSet()) { it.id }
    val slotIndices = HashSet<Int>()
    global.forEachIndexed { index, note ->
        if (note.id in subsetIds) slotIndices.add(index)
    }
    if (slotIndices.size != reorderedSubset.size) return global

    val remaining = global.filterNot { it.id in subsetIds }
    if (remaining.size + reorderedSubset.size != global.size) return global

    val merged = ArrayList<Note>(global.size)
    var subsetIndex = 0
    var remainingIndex = 0
    for (index in global.indices) {
        if (index in slotIndices) {
            merged.add(reorderedSubset[subsetIndex++])
        } else {
            merged.add(remaining[remainingIndex++])
        }
    }
    return merged
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "—"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmBackground,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // The mark sits on the plain background: no badge, no border.
                Icon(
                    painter = painterResource(R.drawable.ic_fragment_mark),
                    contentDescription = null,
                    tint = CharcoalPrimary,
                    modifier = Modifier.size(width = 76.dp, height = 74.dp)
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Fragment",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = CharcoalPrimary,
                    letterSpacing = (-0.3).sp
                )

                Spacer(modifier = Modifier.height(26.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Version", fontSize = 14.sp, color = CharcoalSecondary)
                    Text(
                        text = versionName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalPrimary
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 14.dp),
                    thickness = 0.8.dp,
                    color = CharcoalTertiary.copy(alpha = 0.25f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Author", fontSize = 14.sp, color = CharcoalSecondary)
                    Text(
                        text = "BrT",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalPrimary
                    )
                }

                Spacer(modifier = Modifier.height(26.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("about_close")
                ) {
                    Text(text = "Close", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TagCategoryCard(
    title: String,
    count: Int,
    isUntagged: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 0.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isUntagged) {
                            Text(
                                text = "#",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberAccent
                            )
                        }
                        Text(
                            text = title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CharcoalPrimary
                        )
                    }
                    Text(
                        text = "$count ${if (count == 1) "fragment" else "fragments"}",
                        fontSize = 12.sp,
                        color = CharcoalSecondary
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = CharcoalTertiary.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun NoteCardItem(
    note: Note,
    noteTags: List<Tag>,
    isDragging: Boolean,
    interactionSource: MutableInteractionSource,
    handleModifier: Modifier,
    onNoteClick: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    modifier: Modifier = Modifier,
    searchHighlightQuery: String = ""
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
        NoteCardContent(
            note = note,
            noteTags = noteTags,
            onTogglePin = onTogglePin,
            searchHighlightQuery = searchHighlightQuery
        )
    }
}

@Composable
private fun NoteCardContent(
    note: Note,
    noteTags: List<Tag>,
    onTogglePin: (Note) -> Unit,
    searchHighlightQuery: String = ""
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
                    text = if (searchHighlightQuery.isNotBlank()) highlightText(note.title, searchHighlightQuery) else AnnotatedString(note.title),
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
                    text = if (searchHighlightQuery.isNotBlank()) highlightText(note.content, searchHighlightQuery) else AnnotatedString(note.content),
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
                        text = if (searchHighlightQuery.isNotBlank()) highlightText(note.content, searchHighlightQuery) else AnnotatedString(note.content),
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

        // Tags row on note card
        if (noteTags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                noteTags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFF7F6F2),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "#",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberAccent
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = tag.name,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = CharcoalSecondary
                            )
                        }
                    }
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
            .padding(vertical = 48.dp),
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
            text = "Long-press the Notes tab to capture your first thought.",
            fontSize = 14.sp,
            color = CharcoalSecondary
        )
    }
}

private fun highlightText(
    text: String,
    query: String,
    highlightColor: Color = AmberAccent.copy(alpha = 0.35f)
): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    val builder = AnnotatedString.Builder(text)
    var startIndex = 0
    while (startIndex < text.length) {
        val index = text.indexOf(query, startIndex, ignoreCase = true)
        if (index == -1) break
        builder.addStyle(
            SpanStyle(background = highlightColor),
            index,
            index + query.length
        )
        startIndex = index + query.length
    }
    return builder.toAnnotatedString()
}
