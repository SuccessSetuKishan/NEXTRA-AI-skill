package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AiCharacter
import com.example.data.NextraCatalog
import com.example.data.UserProfile
import com.example.ui.components.CharacterAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraEmerald
import com.example.ui.theme.NextraRose
import com.example.ui.theme.NextraViolet

@Composable
fun CharacterStudioView(
    profile: UserProfile?,
    characters: List<AiCharacter>,
    onSaveCharacter: (AiCharacter) -> Unit,
    onToggleFavorite: (AiCharacter) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onAssignRole: (roleKey: String, charId: String) -> Unit,
    onPreviewVoice: (name: String, pitch: Float, speed: Float) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "AI Character Studio",
                    subtitle = "Assign specialized AI mentors for learning, chat & interviews"
                )
            }
            item {
                GradientButton(
                    text = "Create Custom AI Character",
                    onClick = { showCreateDialog = true },
                    testTag = "character_create_button",
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White) }
                )
            }
            items(characters, key = { it.id }) { char ->
                val isLang = profile?.activeLanguageCharId == char.id
                val isInterview = profile?.activeInterviewCharId == char.id
                val isChat = profile?.activeChatCharId == char.id

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (char.favorite) NextraCyan.copy(alpha = 0.45f) else null
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CharacterAvatar(char.avatarKey, char.name, size = 56.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(char.name, style = MaterialTheme.typography.titleLarge)
                            Text("${char.genderLabel} • ${char.personality}", style = MaterialTheme.typography.bodySmall, color = NextraCyan)
                            Text("Accent: ${char.accent} • Pitch ${"%.2f".format(char.voicePitch)} • Speed ${"%.2f".format(char.voiceSpeed)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onToggleFavorite(char) }) {
                            Icon(
                                if (char.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (char.favorite) NextraRose else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (char.tagline.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(char.tagline, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = isLang,
                                onClick = { onAssignRole("activeLanguageCharId", char.id) },
                                label = { Text(if (isLang) "Teacher ✓" else "Set Teacher") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = isInterview,
                                onClick = { onAssignRole("activeInterviewCharId", char.id) },
                                label = { Text(if (isInterview) "Interviewer ✓" else "Set Interviewer") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = isChat,
                                onClick = { onAssignRole("activeChatCharId", char.id) },
                                label = { Text(if (isChat) "Partner ✓" else "Set Chat") }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onPreviewVoice(char.name, char.voicePitch.toFloat(), char.voiceSpeed.toFloat()) }) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Preview Voice")
                        }
                        if (char.id !in listOf("char_aria", "char_kai", "char_nova")) {
                            IconButton(onClick = { onDeleteCharacter(char.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete character", tint = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            StatusPill("Studio Default", NextraEmerald)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var avatarKey by remember { mutableStateOf("nova") }
        var personality by remember { mutableStateOf(NextraCatalog.personalities.first()) }
        var accent by remember { mutableStateOf("Neutral Global") }
        var genderLabel by remember { mutableStateOf("Custom AI") }
        var instructions by remember { mutableStateOf("Encourage clearly and give step-by-step advice.") }
        var pitch by remember { mutableFloatStateOf(1.0f) }
        var speed by remember { mutableFloatStateOf(1.0f) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create AI Character") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Character Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Text("Avatar Style", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("aria" to "Aria", "kai" to "Kai", "nova" to "Nova").forEach { (k, label) ->
                                FilterChip(selected = avatarKey == k, onClick = { avatarKey = k }, label = { Text(label) })
                            }
                        }
                    }
                    item {
                        Text("Personality", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(NextraCatalog.personalities) { p ->
                                FilterChip(selected = personality == p, onClick = { personality = p }, label = { Text(p) })
                            }
                        }
                    }
                    item {
                        OutlinedTextField(value = accent, onValueChange = { accent = it }, label = { Text("Voice Accent Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Text("Voice Pitch: ${"%.2f".format(pitch)}", style = MaterialTheme.typography.labelSmall)
                        Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.6f..1.6f)
                        Text("Voice Speed: ${"%.2f".format(speed)}", style = MaterialTheme.typography.labelSmall)
                        Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.7f..1.4f)
                    }
                    item {
                        OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Custom System Instructions") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onSaveCharacter(
                                AiCharacter(
                                    name = name.trim(),
                                    avatarKey = avatarKey,
                                    genderLabel = genderLabel,
                                    roleType = "CONVERSATION",
                                    personality = personality,
                                    accent = accent,
                                    voicePitch = pitch.toDouble(),
                                    voiceSpeed = speed.toDouble(),
                                    systemPrompt = instructions,
                                    tagline = "$personality • $accent",
                                    favorite = true
                                )
                            )
                            showCreateDialog = false
                        }
                    }
                ) { Text("Save", color = NextraViolet) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}
