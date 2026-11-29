package com.hexarhythm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF090A0F)
private val Panel = Color(0xFF171923)
private val Muted = Color(0xFF9699AA)
private val Violet = Color(0xFF9B7BFF)
private val Tracks = listOf(
    Track("Midnight City", "M83", "Dream pop"),
    Track("After Dark", "Mr.Kitty", "Electronic"),
    Track("The Less I Know The Better", "Tame Impala", "Indie"),
    Track("Space Song", "Beach House", "Dream pop")
)

data class Track(val title: String, val artist: String, val genre: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Ink,
                surface = Panel,
                primary = Violet,
                onBackground = Color.White,
                onSurface = Color.White
            )) {
                HexarhythmApp()
            }
        }
    }
}

@Composable
fun HexarhythmApp() {
    var selectedTab by remember { mutableStateOf("Home") }
    var query by remember { mutableStateOf("") }
    var selectedTrack by remember { mutableStateOf<Track?>(null) }
    val filteredTracks = Tracks.filter {
        it.title.contains(query, true) || it.artist.contains(query, true)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(42.dp).background(
                        Brush.linearGradient(listOf(Violet, Color(0xFF54D6C8))),
                        RoundedCornerShape(14.dp)
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("H", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("HEXARHYTHM", fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("YOUR SOUND. YOUR SPACE.", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("●", color = Color(0xFF54D6C8), fontSize = 12.sp)
            }

            when (selectedTab) {
                "Search" -> {
                    Text("Find your frequency.", fontSize = 27.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp))
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        placeholder = { Text("Songs, artists, moods...", color = Muted) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Panel,
                            unfocusedContainerColor = Panel,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )
                    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)) {
                        items(filteredTracks) { track -> TrackRow(track) { selectedTrack = track } }
                    }
                }
                "Library" -> {
                    Text("Your library", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(22.dp))
                    Text("Your saved music will live here.", color = Muted, modifier = Modifier.padding(horizontal = 22.dp))
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)
                    ) {
                        item {
                            Column(modifier = Modifier.padding(horizontal = 22.dp)) {
                                Text("MONDAY MOOD, ANY DAY.", color = Violet, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                                Text("Find your
own rhythm.", fontSize = 38.sp, lineHeight = 43.sp, fontWeight = FontWeight.Black)
                                Spacer(Modifier.height(20.dp))
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(165.dp).background(
                                        Brush.linearGradient(listOf(Color(0xFF392B65), Color(0xFF172D3D), Color(0xFF11131C))),
                                        RoundedCornerShape(24.dp)
                                    ).padding(20.dp),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    Column {
                                        Text("A WORLD OF SOUND", color = Color(0xFFBDB0FF), fontSize = 10.sp, letterSpacing = 2.sp)
                                        Text("Discover something
that feels like you.", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.height(28.dp))
                                SectionTitle("Made for your nights", "MIXES")
                                Spacer(Modifier.height(14.dp))
                            }
                        }
                        item {
                            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(listOf("After Hours", "Soft Focus", "Neon Dreams")) { name ->
                                    Column(modifier = Modifier.width(145.dp)) {
                                        Box(modifier = Modifier.size(145.dp).background(
                                            Brush.linearGradient(listOf(Color(0xFF503D82), Color(0xFF1D5260))),
                                            RoundedCornerShape(18.dp)
                                        ), contentAlignment = Alignment.Center) {
                                            Text("✦", fontSize = 42.sp, color = Color.White)
                                        }
                                        Spacer(Modifier.height(9.dp))
                                        Text(name, fontWeight = FontWeight.SemiBold)
                                        Text("CURATED MIX", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                                    }
                                }
                            }
                        }
                        item {
                            Column(modifier = Modifier.padding(horizontal = 22.dp)) {
                                Spacer(Modifier.height(30.dp))
                                SectionTitle("A few starting points", "SUGGESTED")
                                Spacer(Modifier.height(12.dp))
                                Tracks.take(3).forEach { track ->
                                    TrackRow(track) { selectedTrack = track }
                                }
                            }
                        }
                    }
                }
            }

            selectedTrack?.let { track ->
                Row(
                    modifier = Modifier.fillMaxWidth().background(Panel).clickable { }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(42.dp).background(Violet, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        Text("♫", color = Ink, fontSize = 22.sp)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(track.title, fontWeight = FontWeight.SemiBold)
                        Text(track.artist, color = Muted, fontSize = 12.sp)
                    }
                    Text("PREVIEW", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF101119)).padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("Home", "Search", "Library").forEach { tab ->
                    Column(
                        modifier = Modifier.clickable { selectedTab = tab }.padding(horizontal = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            when (tab) { "Home" -> "⌂"; "Search" -> "⌕"; else -> "▤" },
                            color = if (selectedTab == tab) Violet else Muted,
                            fontSize = 23.sp
                        )
                        Text(tab, color = if (selectedTab == tab) Color.White else Muted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(title: String, eyebrow: String) {
    Column {
        Text(eyebrow, color = Violet, fontSize = 9.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold)
        Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TrackRow(track: Track, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp).background(
            Brush.linearGradient(listOf(Color(0xFF3E3565), Color(0xFF1D4950))),
            RoundedCornerShape(12.dp)
        ), contentAlignment = Alignment.Center) {
            Text("♫", fontSize = 23.sp, color = Color.White)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(track.artist, color = Muted, fontSize = 12.sp)
        }
        Text("•••", color = Muted, fontSize = 17.sp)
    }
}
