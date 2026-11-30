package com.hexarhythm

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun ProfileAvatarButton(onClick: () -> Unit) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf<CommunityProfile?>(null) }
    LaunchedEffect(CommunityUploadRepository.currentUserId(context)) {
        profile = runCatching { CommunityUploadRepository.loadProfile(context) }.getOrNull()
    }
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF9D6BFF), Color(0xFF382064))))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (profile?.avatarUrl != null) {
            AsyncImage(model = profile?.avatarUrl, contentDescription = "Open public profile", modifier = Modifier.fillMaxSize().clip(CircleShape))
        } else {
            Text(profile?.username?.firstOrNull()?.uppercaseChar()?.toString() ?: "•", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ProfileSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<CommunityProfile?>(null) }
    var username by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var pronouns by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var uploads by remember { mutableStateOf<List<CommunityTrack>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var emailDialog by remember { mutableStateOf(false) }
    var passwordDialog by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            runCatching { CommunityUploadRepository.uploadProfileAvatar(context, uri, context.contentResolver.getType(uri) ?: "image/jpeg") }
                .onSuccess { message = "Profile picture updated."; revision++ }
                .onFailure { error = it.message ?: "Could not upload profile picture." }
            busy = false
        }
    }

    LaunchedEffect(revision) {
        busy = true
        runCatching { CommunityUploadRepository.loadProfile(context) }
            .onSuccess {
                profile = it
                username = it.username
                email = it.email
                newEmail = it.email
                description = it.description
                pronouns = it.pronouns
            }
            .onFailure { error = it.message ?: "Could not load your profile." }
        uploads = runCatching { CommunityUploadRepository.loadOwnProfileUploads(context) }.getOrDefault(emptyList())
        busy = false
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Back") }
            Text("Your profile", fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF30204B), Color(0xFF17151D))))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(104.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF9D6BFF), Color(0xFF382064))))
                            .clickable(enabled = !busy) { imagePicker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (profile?.avatarUrl != null) AsyncImage(model = profile?.avatarUrl, contentDescription = "Profile picture", modifier = Modifier.fillMaxSize().clip(CircleShape))
                        else Text(username.firstOrNull()?.uppercaseChar()?.toString() ?: "?", fontSize = 42.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Change profile picture", tint = Color.White, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(19.dp))
                    }
                    Text("Tap to change profile picture", color = Color(0xFFB9ADC9), fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                    Text(username.ifBlank { "Your username" }, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    profile?.let { Text("PUBLIC ID ${it.publicId}", color = Color(0xFFB9ADC9), fontSize = 10.sp, letterSpacing = 1.sp) }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().background(Color(0xFF121216), RoundedCornerShape(18.dp)).padding(16.dp)) {
                    Text("Public profile", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    OutlinedTextField(username, { username = it.take(24) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(description, { description = it.take(300) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Description / bio") }, minLines = 3, maxLines = 4)
                    OutlinedTextField(pronouns, { pronouns = it.take(40) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Pronouns (optional)") }, singleLine = true)
                    Button(
                        enabled = !busy && username.trim().length in 3..24,
                        onClick = {
                            scope.launch {
                                busy = true; error = null; message = null
                                runCatching { CommunityUploadRepository.saveProfileDetails(context, username, description, pronouns) }
                                    .onSuccess { message = "Public profile saved."; revision++ }
                                    .onFailure { error = it.message ?: "Could not save profile." }
                                busy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9D6BFF), contentColor = Color.Black)
                    ) { Text("SAVE PROFILE") }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().background(Color(0xFF121216), RoundedCornerShape(18.dp)).padding(16.dp)) {
                    Text("Account settings", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Gmail", color = Color(0xFF9C9CAB), fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
                    Text(email, fontSize = 14.sp)
                    TextButton(onClick = { newEmail = email; emailDialog = true }) { Text("CHANGE GMAIL", color = Color(0xFFB99AFF)) }
                    HorizontalDivider(color = Color(0xFF303038))
                    TextButton(onClick = { newPassword = ""; passwordDialog = true }) { Text("CHANGE PASSWORD", color = Color(0xFFB99AFF)) }
                    Text("Changing your Gmail may require confirming the new address from your inbox.", color = Color(0xFF9C9CAB), fontSize = 11.sp)
                }
            }
            item {
                Column(Modifier.fillMaxWidth().background(Color(0xFF121216), RoundedCornerShape(18.dp)).padding(16.dp)) {
                    Text("Music on your profile", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Only music uploaded to Hexarhythm can be shown here. Imported files stay private.", color = Color(0xFF9C9CAB), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    if (uploads.isEmpty()) Text("You have no community uploads yet. Upload a track from the Upload tab.", color = Color(0xFF9C9CAB), fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                    uploads.forEach { track ->
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(track.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(track.artist, fontSize = 11.sp, color = Color(0xFF9C9CAB))
                            }
                            Switch(checked = track.profileVisible, onCheckedChange = { visible ->
                                scope.launch {
                                    runCatching { CommunityUploadRepository.setOwnProfileVisibility(context, track.id, visible) }
                                        .onSuccess { uploads = uploads.map { item -> if (item.id == track.id) item.copy(profileVisible = visible) else item } }
                                        .onFailure { error = it.message ?: "Could not update song visibility." }
                                }
                            })
                        }
                    }
                }
            }
            item { TextButton(onClick = { CommunityUploadRepository.signOut(context); onBack() }) { Text("SIGN OUT", color = Color(0xFFFF8A8A)) } }
            item {
                message?.let { Text(it, color = Color(0xFF9DDBB2), fontSize = 12.sp) }
                error?.let { Text(it, color = Color(0xFFFF8A8A), fontSize = 12.sp) }
            }
        }
    }

    if (emailDialog) AlertDialog(
        onDismissRequest = { emailDialog = false },
        title = { Text("Change Gmail") },
        text = { OutlinedTextField(newEmail, { newEmail = it }, label = { Text("New Gmail address") }, singleLine = true) },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                scope.launch {
                    busy = true; error = null
                    runCatching { CommunityUploadRepository.changeAccountEmail(context, newEmail) }
                        .onSuccess { message = "Confirmation requested. Check the new Gmail address to complete the change."; emailDialog = false }
                        .onFailure { error = it.message ?: "Could not change Gmail." }
                    busy = false
                }
            }) { Text("SEND CONFIRMATION") }
        },
        dismissButton = { TextButton(onClick = { emailDialog = false }) { Text("CANCEL") } }
    )

    if (passwordDialog) AlertDialog(
        onDismissRequest = { passwordDialog = false },
        title = { Text("Change password") },
        text = { OutlinedTextField(newPassword, { newPassword = it }, label = { Text("New password") }, singleLine = true) },
        confirmButton = {
            TextButton(enabled = !busy && newPassword.length >= 8, onClick = {
                scope.launch {
                    busy = true; error = null
                    runCatching { CommunityUploadRepository.changeAccountPassword(context, newPassword) }
                        .onSuccess { message = "Password updated."; passwordDialog = false }
                        .onFailure { error = it.message ?: "Could not update password." }
                    busy = false
                }
            }) { Text("UPDATE PASSWORD") }
        },
        dismissButton = { TextButton(onClick = { passwordDialog = false }) { Text("CANCEL") } }
    )
}


@Composable
fun PublicProfilePreviewDialog(
    profile: CommunityPublicProfile,
    tracks: List<CommunityTrack>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("CLOSE", color = Color(0xFFB99AFF)) } },
        title = { Text("Public profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(88.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF9D6BFF), Color(0xFF382064)))),
                    contentAlignment = Alignment.Center
                ) {
                    if (!profile.avatarUrl.isNullOrBlank()) {
                        AsyncImage(model = profile.avatarUrl, contentDescription = "Profile picture", modifier = Modifier.fillMaxSize().clip(CircleShape))
                    } else {
                        Text(profile.username.firstOrNull()?.uppercaseChar()?.toString() ?: "?", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(profile.username, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                Text("ID ${profile.publicId}", color = Color(0xFF9C9CAB), fontSize = 11.sp)
                if (profile.pronouns.isNotBlank()) Text(profile.pronouns, color = Color(0xFFB99AFF), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                if (profile.description.isNotBlank()) Text(profile.description, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
                Text("UPLOADED MUSIC", color = Color(0xFFB99AFF), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.align(Alignment.Start).padding(top = 18.dp, bottom = 6.dp))
                if (tracks.isEmpty()) {
                    Text("No public uploads yet.", color = Color(0xFF9C9CAB), fontSize = 12.sp, modifier = Modifier.align(Alignment.Start))
                } else {
                    tracks.take(12).forEach { track ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Text(track.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(track.artist, color = Color(0xFF9C9CAB), fontSize = 11.sp)
                        }
                    }
                }
            }
        },
        containerColor = Color(0xFF17151D),
        titleContentColor = Color.White,
        textContentColor = Color.White
    )
}
