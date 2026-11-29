package com.hexarhythm

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val UploadViolet = Color(0xFF9D6BFF)
private val UploadPanel = Color(0xFF121216)
private val UploadMuted = Color(0xFF9C9CAB)

@Composable
fun CommunityUploadScreen(
    onPlay: (Track) -> Unit,
    onFavorite: (Track) -> Unit,
    isFavorite: (Track) -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var feed by remember { mutableStateOf<List<CommunityTrack>>(emptyList()) }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("") }
    var termsAccepted by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf<CommunityProfile?>(null) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var pendingVerificationEmail by remember { mutableStateOf<String?>(null) }
    var resendCooldown by remember { mutableIntStateOf(0) }
    var policyPage by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedDuration by remember { mutableStateOf(0) }
    var selectedSize by remember { mutableStateOf(0L) }
    var selectedMime by remember { mutableStateOf("audio/mpeg") }
    var createAccount by remember { mutableStateOf(false) }
    var rightsConfirmed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf(0f) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var starred by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reportingTrack by remember { mutableStateOf<CommunityTrack?>(null) }
    var reportReason by remember { mutableStateOf("Copyright or unauthorized content") }
    var profileSearch by remember { mutableStateOf("") }
    var profileResults by remember { mutableStateOf<List<CommunityPublicProfile>>(emptyList()) }
    var viewedProfile by remember { mutableStateOf<CommunityProfile?>(null) }
    var viewedTracks by remember { mutableStateOf<List<CommunityTrack>>(emptyList()) }
    var ownProfileTracks by remember { mutableStateOf<List<CommunityTrack>>(emptyList()) }
    val currentUserId = CommunityUploadRepository.currentUserId(context)
    val signedIn = currentUserId != null && profile != null

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val details = withContext(Dispatchers.IO) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        val size = CommunityUploadRepository.fileSize(context, uri)
                        Triple(duration, size, context.contentResolver.getType(uri) ?: "application/octet-stream")
                    } finally {
                        retriever.release()
                    }
                }
                selectedUri = uri
                selectedDuration = (details.first / 1000L).toInt()
                selectedSize = details.second
                selectedMime = details.third
                error = when {
                    selectedDuration <= 0 -> "Could not read the audio duration."
                    selectedDuration > 600 -> "This track is longer than 10 minutes."
                    selectedSize > 45L * 1024L * 1024L -> "Maximum upload size is 45 MB."
                    else -> null
                }
            }
        }
    }

    LaunchedEffect(resendCooldown) {
        if (resendCooldown > 0) {
            kotlinx.coroutines.delay(1000)
            resendCooldown -= 1
        }
    }

    LaunchedEffect(refresh) {
        if (CommunityUploadRepository.isConfigured) {
            busy = true
            runCatching { CommunityUploadRepository.loadFeed(context) }
                .onSuccess { feed = it; error = null }
                .onFailure { error = it.message ?: "Could not load community uploads." }
            if (CommunityUploadRepository.currentUserId(context) != null) {
                profile = runCatching { CommunityUploadRepository.loadProfile(context) }.getOrNull()
                starred = runCatching { CommunityUploadRepository.loadStarredIds(context) }.getOrDefault(emptySet())
                ownProfileTracks = runCatching { CommunityUploadRepository.loadProfileUploads(context, CommunityUploadRepository.currentUserId(context).orEmpty()) }.getOrDefault(emptyList())
            } else {
                profile = null
                starred = emptySet()
                ownProfileTracks = emptyList()
            }
            busy = false
        }
    }

    fun refreshFeed() { refresh++ }
    fun uploadTrack() {
        val uri = selectedUri ?: return
        if (!rightsConfirmed) { error = "Confirm that you own this music or have permission to share it."; return }
        if (title.isBlank() || artist.isBlank()) { error = "Add a title and artist first."; return }
        if (selectedDuration !in 1..600) { error = "Uploads must be 10 minutes or shorter."; return }
        if (selectedSize <= 0L || selectedSize > 45L * 1024L * 1024L) { error = "The file must be under 45 MB."; return }
        scope.launch {
            busy = true
            error = null
            runCatching {
                CommunityUploadRepository.upload(
                    context, uri, title, artist, selectedDuration, selectedSize, selectedMime,
                    onProgress = { uploaded ->
                        uploadProgress = (uploaded.toFloat() / selectedSize.toFloat()).coerceIn(0f, 1f)
                    }
                )
            }.onSuccess {
                message = "Your track is now public."
                uploadProgress = 0f
                title = ""; artist = ""; selectedUri = null; selectedDuration = 0; selectedSize = 0L; rightsConfirmed = false
                refreshFeed()
            }.onFailure { error = it.message ?: "Upload failed." }
            busy = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Upload", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Share music with the Hexarhythm community.", color = UploadMuted, fontSize = 13.sp)
        }
        if (!CommunityUploadRepository.isConfigured) {
            item {
                Column(Modifier.fillMaxWidth().background(UploadPanel, RoundedCornerShape(18.dp)).padding(16.dp)) {
                    Text("Connect your Supabase project", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("The Upload page is ready, but public uploads need your Supabase project URL and anon key configured in the build. The SQL setup is included in the repository.", color = UploadMuted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        } else if (!signedIn) {
            item {
                Column(Modifier.fillMaxWidth().background(UploadPanel, RoundedCornerShape(18.dp)).padding(16.dp)) {
                    Text(if (createAccount) "Create your account" else "Sign in to Hexarhythm", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(10.dp))
                    if (createAccount) {
                        OutlinedTextField(username, { username = it.take(24) }, modifier = Modifier.fillMaxWidth(), label = { Text("Wanted username") }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.filterNot(Char::isWhitespace) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Gmail address") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    if (createAccount) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(ageText, { ageText = it.filter(Char::isDigit).take(3) }, modifier = Modifier.fillMaxWidth(), label = { Text("Age") }, singleLine = true)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = termsAccepted, onCheckedChange = { termsAccepted = it })
                            Text("I agree to the", color = UploadMuted, fontSize = 11.sp)
                            Spacer(Modifier.width(3.dp))
                            Text("Terms of Service", color = UploadViolet, fontSize = 11.sp, modifier = Modifier.clickable { policyPage = "Terms of Service" })
                            Text(" and ", color = UploadMuted, fontSize = 11.sp)
                            Text("Privacy Policy", color = UploadViolet, fontSize = 11.sp, modifier = Modifier.clickable { policyPage = "Privacy Policy" })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    tint = UploadMuted
                                )
                            }
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        enabled = !busy && email.endsWith("@gmail.com", ignoreCase = true) && password.length >= 6 &&
                            (!createAccount || (username.trim().length >= 3 && (ageText.toIntOrNull() ?: 0) in 13..120 && termsAccepted)),
                        onClick = {
                            scope.launch {
                                busy = true; error = null; message = null
                                runCatching { CommunityUploadRepository.signIn(context, email, password, createAccount, username, ageText.toIntOrNull() ?: 0, termsAccepted) }
                                    .onSuccess {
                                        if (createAccount) {
                                            pendingVerificationEmail = email.trim()
                                            createAccount = false
                                            resendCooldown = 60
                                            message = "Account created. Check your Gmail and confirm within 60 seconds. You can request another link if it expires."
                                        } else {
                                            pendingVerificationEmail = null
                                            message = "Signed in."
                                        }
                                        refreshFeed()
                                    }
                                    .onFailure { error = it.message ?: "Authentication failed." }
                                busy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = UploadViolet, contentColor = Color.Black)
                    ) { Text(if (busy) "PLEASE WAIT..." else if (createAccount) "CREATE ACCOUNT" else "SIGN IN", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { createAccount = !createAccount }) {
                        Text(if (createAccount) "Already have an account? Sign in" else "New here? Create an account", color = UploadViolet)
                    }
                    if (pendingVerificationEmail != null && !createAccount) {
                        Text("Waiting for confirmation: " + pendingVerificationEmail.orEmpty(), color = UploadMuted, fontSize = 11.sp)
                        TextButton(
                            enabled = !busy && resendCooldown == 0,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    runCatching { CommunityUploadRepository.resendSignupVerification(context, pendingVerificationEmail.orEmpty()) }
                                        .onSuccess {
                                            resendCooldown = 60
                                            message = "A new confirmation email has been sent. The previous link may no longer work."
                                        }
                                        .onFailure { error = it.message ?: "Could not resend the confirmation email." }
                                    busy = false
                                }
                            }
                        ) {
                            Text(if (resendCooldown > 0) "RESEND IN " + resendCooldown + "s" else "RESEND VERIFICATION EMAIL", color = UploadViolet)
                        }
                    }
                }
            }
        } else if (currentUserId != null && profile == null) {
            item { Text("Loading verified account profile…", color = UploadMuted) }
        } else {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Signed in", color = UploadViolet, fontWeight = FontWeight.SemiBold)
                        profile?.let { Text("@${it.username} · ID ${it.publicId}", color = UploadMuted, fontSize = 11.sp) }
                    }
                    TextButton(onClick = { CommunityUploadRepository.signOut(context); profile = null; refreshFeed() }) { Text("SIGN OUT", color = UploadMuted) }
                }
                Column(Modifier.fillMaxWidth().background(UploadPanel, RoundedCornerShape(18.dp)).padding(16.dp)) {
                    Text("Your public profile", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    profile?.let { Text("@${it.username} · ID ${it.publicId}", color = UploadMuted, fontSize = 12.sp) }
                    Text("Only tracks you upload here can appear on your profile. Imported music stays private on this device.", color = UploadMuted, fontSize = 11.sp, lineHeight = 16.sp)
                    if (ownProfileTracks.isEmpty()) Text("Your profile has no public uploads yet.", color = UploadMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    ownProfileTracks.forEach { uploaded ->
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(uploaded.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(uploaded.artist, color = UploadMuted, fontSize = 11.sp)
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    runCatching { CommunityUploadRepository.setOwnProfileVisibility(context, uploaded.id, !uploaded.profileVisible) }
                                        .onSuccess { refreshFeed() }
                                        .onFailure { error = it.message ?: "Could not update profile visibility." }
                                }
                            }) { Text(if (uploaded.profileVisible) "HIDE" else "SHOW", color = UploadViolet, fontSize = 10.sp) }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Find people", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    OutlinedTextField(profileSearch, { profileSearch = it.take(40) }, modifier = Modifier.fillMaxWidth(), label = { Text("Search usernames or public IDs") }, singleLine = true)
                    Row {
                        TextButton(enabled = profileSearch.trim().length >= 2 && !busy, onClick = {
                            scope.launch {
                                runCatching { CommunityUploadRepository.searchPublicProfiles(context, profileSearch) }
                                    .onSuccess { profileResults = it }
                                    .onFailure { error = it.message ?: "Could not search profiles." }
                            }
                        }) { Text("SEARCH", color = UploadViolet) }
                        TextButton(onClick = { viewedProfile = null; viewedTracks = emptyList(); profileResults = emptyList() }) { Text("CLEAR", color = UploadMuted) }
                    }
                    profileResults.forEach { result ->
                        Row(Modifier.fillMaxWidth().clickable {
                            scope.launch {
                                runCatching { CommunityUploadRepository.loadProfileUploads(context, result.authUserId) }
                                    .onSuccess { viewedProfile = result; viewedTracks = it }
                                    .onFailure { error = it.message ?: "Could not open profile." }
                            }
                        }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("@${result.username}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("ID ${result.publicId}", color = UploadMuted, fontSize = 10.sp)
                            }
                            Text("VIEW", color = UploadViolet, fontSize = 11.sp)
                        }
                    }
                    viewedProfile?.let { viewed ->
                        Text("Public uploads by @${viewed.username}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        if (viewedTracks.isEmpty()) Text("No public uploads.", color = UploadMuted, fontSize = 12.sp)
                        viewedTracks.forEach { uploaded ->
                            Text("${uploaded.title} · ${uploaded.artist}", color = UploadMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().background(UploadPanel, RoundedCornerShape(18.dp)).padding(16.dp)) {
                    Text("Share a track", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Track title") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(artist, { artist = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Artist name") }, singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.CloudUpload, null)
                        Spacer(Modifier.width(8.dp))
                        Text(selectedUri?.let { "Audio selected · ${selectedDuration / 60}:${(selectedDuration % 60).toString().padStart(2, '0')}" } ?: "Choose audio file")
                    }
                    Text("Maximum duration: 10:00 · Maximum file size: 45 MB", color = UploadMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = rightsConfirmed, onCheckedChange = { rightsConfirmed = it })
                        Text("I own this music or have permission to distribute it publicly.", color = UploadMuted, fontSize = 11.sp)
                    }
                    Button(onClick = ::uploadTrack, enabled = !busy && selectedUri != null && rightsConfirmed && title.isNotBlank() && artist.isNotBlank(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = UploadViolet, contentColor = Color.Black)) {
                        Text(if (busy) "UPLOADING..." else "PUBLISH TRACK", fontWeight = FontWeight.Bold)
                    }
                    if (busy && selectedUri != null) {
                        LinearProgressIndicator(
                            progress = { uploadProgress },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            color = UploadViolet,
                            trackColor = Color(0xFF30283D)
                        )
                        Text("${(uploadProgress * 100).toInt()}% uploaded", color = UploadMuted, fontSize = 11.sp)
                    }
                }
            }
        }
        if (message != null) item { Text(message!!, color = UploadViolet, fontSize = 12.sp) }
        if (error != null) item { Text(error!!, color = Color(0xFFFF8A8A), fontSize = 12.sp) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Community uploads", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = ::refreshFeed) { Text("REFRESH", color = UploadViolet) }
            }
            Text("★ Stars are community ratings. ♥ Hearts are your personal favorites.", color = UploadMuted, fontSize = 11.sp)
        }
        if (busy && feed.isEmpty()) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = UploadViolet) }
        if (feed.isEmpty() && !busy && CommunityUploadRepository.isConfigured) item {
            Text("No public uploads yet. Be the first to share a track.", color = UploadMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        }
        items(feed, key = { it.id }) { item ->
            val track = Track(
                id = "community:${item.id}",
                title = item.title,
                artist = item.artist,
                genre = "Community upload",
                artworkUrl = null,
                durationSeconds = item.durationSeconds,
                streamUrl = item.streamUrl,
                source = "Hexarhythm Community"
            )
            Row(Modifier.fillMaxWidth().background(UploadPanel, RoundedCornerShape(16.dp)).clickable { scope.launch { runCatching { CommunityUploadRepository.recordPlay(context, item.id) } }; onPlay(track) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(Brush.linearGradient(listOf(Color(0xFF56348B), Color(0xFF171020))), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
                    Text(item.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(item.artist + " · ${item.durationSeconds / 60}:${(item.durationSeconds % 60).toString().padStart(2, '0')}", color = UploadMuted, fontSize = 11.sp, maxLines = 1)
                }
                IconButton(onClick = { onFavorite(track) }) {
                    Icon(if (isFavorite(track)) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, tint = if (isFavorite(track)) UploadViolet else UploadMuted)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        enabled = signedIn && !busy,
                        onClick = {
                            val willStar = item.id !in starred
                            scope.launch {
                                runCatching { CommunityUploadRepository.setStar(context, item.id, willStar) }
                                    .onSuccess { starred = if (willStar) starred + item.id else starred - item.id; refreshFeed() }
                                    .onFailure { error = it.message ?: "Could not update star." }
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Star, null, tint = if (item.id in starred) UploadViolet else UploadMuted)
                    }
                    Text(item.starCount.toString(), color = UploadMuted, fontSize = 10.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(
                        enabled = signedIn && !busy,
                        onClick = { reportingTrack = item; reportReason = "Copyright or unauthorized content" }
                    ) { Text("REPORT", color = UploadMuted, fontSize = 10.sp) }
                    if (item.uploaderId == currentUserId) {
                        TextButton(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    runCatching { CommunityUploadRepository.deleteOwnTrack(context, item) }
                                        .onSuccess { message = "Your upload was deleted."; refreshFeed() }
                                        .onFailure { error = it.message ?: "Could not delete upload." }
                                    busy = false
                                }
                            }
                        ) { Text("DELETE", color = Color(0xFFFF8A8A), fontSize = 10.sp) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    policyPage?.let { page ->
        val policyText = if (page == "Terms of Service") {
            """By creating a Hexarhythm account, you agree to these rules:

1. Eligibility and account details
Provide accurate account information and meet the minimum age shown in the registration form. Keep your password private. You are responsible for activity performed through your account.

2. Music you upload
Only upload music that you created or that you have explicit permission and all necessary rights to distribute publicly. Do not upload copyrighted recordings, samples, artwork, or other material without permission. A checkbox is not a substitute for owning the required rights.

3. Public sharing
Tracks you publish, their titles, artist names, public username, and community rating information may be visible to other Hexarhythm users and may be streamed publicly. Do not include private information in track names or descriptions.

4. Prohibited content and enforcement
Do not upload unlawful, abusive, deceptive, infringing, or otherwise harmful content. Users may report tracks. Hexarhythm may remove reported content or restrict accounts when reasonably necessary to protect users or comply with law.

5. Your responsibility
You retain ownership of content you own. By publishing it, you grant Hexarhythm the limited permission needed to store, display, and stream it as part of the community feature. You must remove content you no longer have permission to share.

6. Availability and changes
Community features may change or become unavailable. These terms may be updated; continued use after an update means you accept the revised terms."""
        } else {
            """Hexarhythm collects only the information needed to operate community accounts and uploads.

Information collected
When you register, the app sends your username, Gmail address, age, account identifier, and confirmation that you accepted the policies to the Supabase project used by Hexarhythm. Supabase Auth processes your login credentials; the app does not store your password in its local preferences.

Community activity
If you upload a track, Hexarhythm stores the audio file and its title, artist, duration, uploader ID, and upload date. Your public username and assigned four-digit community ID may be shown with your account. Stars and reports are associated with your account.

How information is used
This information is used to authenticate accounts, display community uploads, play shared tracks, maintain ratings, process reports, and protect the service.

Sharing and visibility
Community audio and track metadata are public so other users can discover and stream uploads. Account profile details and report records are restricted by database access rules. Do not upload personal or confidential information.

Storage and deletion
Your account and community data are stored in the Supabase project configured for Hexarhythm. You can delete your own community uploads in the app. Deleting an upload removes its associated audio and track record. Account deletion or other data requests may require contacting the service operator.

Security and contact
The app uses Supabase authentication and database access policies, but no online service can guarantee absolute security. For privacy questions or data requests, contact the Hexarhythm developer through the project's GitHub repository."""
        }
        AlertDialog(
            onDismissRequest = { policyPage = null },
            title = { Text(page) },
            text = {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                    Text(policyText, color = UploadMuted, fontSize = 13.sp, lineHeight = 19.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { policyPage = null }) { Text("CLOSE", color = UploadViolet) }
            },
            containerColor = UploadPanel,
            titleContentColor = Color.White
        )
    }

    reportingTrack?.let { reported ->
        AlertDialog(
            onDismissRequest = { if (!busy) reportingTrack = null },
            title = { Text("Report this upload") },
            text = {
                Column {
                    Text("Tell us why this track should be reviewed.", color = UploadMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it.take(300) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Reason") },
                        minLines = 2,
                        maxLines = 4
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && reportReason.trim().length in 5..300,
                    onClick = {
                        scope.launch {
                            busy = true
                            runCatching { CommunityUploadRepository.reportTrack(context, reported.id, reportReason) }
                                .onSuccess { message = "Report submitted for review."; reportingTrack = null }
                                .onFailure { error = it.message ?: "Could not submit report." }
                            busy = false
                        }
                    }
                ) { Text(if (busy) "SENDING..." else "SUBMIT REPORT", color = UploadViolet) }
            },
            dismissButton = {
                TextButton(onClick = { reportingTrack = null }, enabled = !busy) { Text("CANCEL") }
            },
            containerColor = UploadPanel,
            titleContentColor = Color.White,
            textContentColor = Color.White
        )
    }
}
