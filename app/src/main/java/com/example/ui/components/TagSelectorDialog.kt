package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.Tag
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.WarmBackground

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagSelectorDialog(
    isOpen: Boolean,
    availableTags: List<Tag>,
    initialSelectedTagIds: List<Long>,
    onConfirm: (List<Long>) -> Unit,
    onDismiss: () -> Unit,
    onCreateTag: (String) -> Tag,
    onDeleteTag: (Long) -> Unit = {}
) {
    if (!isOpen) return

    var draftSelectedIds by remember(initialSelectedTagIds) {
        mutableStateOf(initialSelectedTagIds)
    }
    var newTagName by remember { mutableStateOf("") }
    var hintMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isOpen) {
        draftSelectedIds = initialSelectedTagIds
        newTagName = ""
        hintMessage = null
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .testTag("tag_selector_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(AmberAccent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Label,
                                contentDescription = null,
                                tint = AmberAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Tags",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = CharcoalPrimary
                            )
                            val subtitle = when {
                                draftSelectedIds.size == 1 -> "1 tag selected"
                                draftSelectedIds.size > 1 -> "${draftSelectedIds.size} tags selected"
                                else -> "Categorize your notes"
                            }
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = CharcoalSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("tag_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = CharcoalSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Input + Create Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = {
                            newTagName = it
                            if (hintMessage != null) hintMessage = null
                        },
                        placeholder = {
                            Text(
                                text = "New tag name...",
                                fontSize = 13.sp,
                                color = CharcoalTertiary
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = CardWhite,
                            unfocusedContainerColor = CardWhite,
                            focusedIndicatorColor = AmberAccent,
                            unfocusedIndicatorColor = CardBorder
                        ),
                        textStyle = TextStyle(fontSize = 13.sp, color = CharcoalPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("new_tag_input")
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            val trimmed = newTagName.trim()
                            if (trimmed.isEmpty()) return@Button

                            val existing = availableTags.find {
                                it.name.trim().equals(trimmed, ignoreCase = true)
                            }

                            if (existing != null) {
                                if (!draftSelectedIds.contains(existing.id)) {
                                    draftSelectedIds = draftSelectedIds + existing.id
                                }
                                hintMessage = "Existing tag \"${existing.name}\" selected"
                                newTagName = ""
                            } else {
                                val created = onCreateTag(trimmed)
                                if (!draftSelectedIds.contains(created.id)) {
                                    draftSelectedIds = draftSelectedIds + created.id
                                }
                                hintMessage = null
                                newTagName = ""
                            }
                        },
                        enabled = newTagName.trim().isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("add_tag_button")
                    ) {
                        Text(
                            text = "Add",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (hintMessage != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = hintMessage!!,
                        fontSize = 11.sp,
                        color = AmberAccent,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tag Chips
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp, max = 200.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (availableTags.isEmpty()) {
                        Text(
                            text = "No tags yet. Enter a name above to create your first tag.",
                            fontSize = 12.sp,
                            color = CharcoalTertiary,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(vertical = 16.dp)
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            availableTags.forEach { tag ->
                                val isSelected = draftSelectedIds.contains(tag.id)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isSelected) AmberAccent.copy(alpha = 0.15f)
                                            else CardWhite
                                        )
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) AmberAccent else CardBorder,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                                        .testTag("tag_chip_${tag.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        // Tag selection toggle
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.clickable {
                                                draftSelectedIds = if (isSelected) {
                                                    draftSelectedIds - tag.id
                                                } else {
                                                    draftSelectedIds + tag.id
                                                }
                                            }
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = AmberAccent,
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .padding(end = 4.dp)
                                                )
                                            }
                                            Text(
                                                text = tag.name,
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isSelected) AmberAccent else CharcoalSecondary
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))

                                        // Delete tag button
                                        IconButton(
                                            onClick = {
                                                onDeleteTag(tag.id)
                                                draftSelectedIds = draftSelectedIds - tag.id
                                            },
                                            modifier = Modifier
                                                .size(20.dp)
                                                .testTag("delete_tag_${tag.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Delete tag ${tag.name}",
                                                tint = CharcoalTertiary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Actions: Cancel & Done
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("tag_dialog_cancel")
                    ) {
                        Text(
                            text = "Cancel",
                            color = CharcoalSecondary,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            onConfirm(draftSelectedIds)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("tag_dialog_confirm")
                    ) {
                        Text(
                            text = "Done",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
