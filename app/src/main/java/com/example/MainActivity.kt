package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.VideoView
import android.widget.MediaController
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.Playlist
import com.example.data.Song
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SophisticatedBackground
import com.example.ui.theme.SophisticatedPrimary
import com.example.ui.theme.SophisticatedOnPrimary
import com.example.ui.theme.SophisticatedSecondary
import com.example.ui.theme.SophisticatedOnSecondary
import com.example.ui.theme.SophisticatedOnBackground
import com.example.ui.theme.SophisticatedTextSecondary
import com.example.ui.theme.SophisticatedOutline
import com.example.ui.theme.SophisticatedItemBg
import com.example.ui.theme.SophisticatedSurfaceVariant
import com.example.ui.theme.SophisticatedGreenStatus
import com.example.ui.theme.SophisticatedGold
import com.example.ui.theme.SophisticatedPink

import com.example.ui.viewmodel.KaraokeViewModel
import kotlinx.coroutines.delay
import java.util.regex.Pattern

val NeonCyan = SophisticatedPrimary
val NeonPink = SophisticatedPink
val NeonGold = SophisticatedGold
val NeonPurple = SophisticatedOnPrimary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    KaraokeAppScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KaraokeAppScreen() {
    val viewModel: KaraokeViewModel = viewModel()
    val context = LocalContext.current

    val searchResults by viewModel.searchResults.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val offlineSongs by viewModel.offlineSongs.collectAsState()
    val activeSong by viewModel.activeSong.collectAsState()
    val currentQueue by viewModel.currentQueue.collectAsState()
    val activePlaylist by viewModel.activePlaylist.collectAsState()
    val playlistSongs by viewModel.songsInActivePlaylist.collectAsState()
    val downloadingSongs by viewModel.downloadingSongs.collectAsState()
    val micEnabled by viewModel.micEnabled.collectAsState()
    val micError by viewModel.micErrorMessage.collectAsState()

    var selectedTab by remember { mutableStateOf(0) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistNameInput by remember { mutableStateOf("") }
    var playlistDescInput by remember { mutableStateOf("") }
    var activePlaylistForSongAdd by remember { mutableStateOf<Song?>(null) }
    var showAddSongToPlaylistSheet by remember { mutableStateOf(false) }

    // Launcher for Mic Recording Permissions
    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.toggleMicrophone(context)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Filled.Search, contentDescription = "Search YouTube") },
                        label = { Text("Search") },
                        modifier = Modifier.testTag("tab_search")
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Filled.LibraryMusic, contentDescription = "Library & Playlists") },
                        label = { Text("Library") },
                        modifier = Modifier.testTag("tab_library")
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Filled.Group, contentDescription = "Party Hub") },
                        label = { Text("Party Hub") },
                        modifier = Modifier.testTag("tab_party_hub")
                    )
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.background,
                                Color(0xFF111014)
                            )
                        )
                    )
            ) {
                // Glow Neon Top bar Header
                HeaderBlock(
                    micEnabled = micEnabled,
                    onMicToggle = {
                        if (micEnabled) {
                            viewModel.toggleMicrophone(context)
                        } else {
                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                )

                // Error alert for mic loop
                micError?.let {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp, 8.dp)
                    ) {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Main Section Router
                when (selectedTab) {
                    0 -> SearchTabContent(
                        query = searchQuery,
                        onQueryChanged = { viewModel.onSearchQueryChanged(it) },
                        songs = searchResults,
                        downloadingSongs = downloadingSongs,
                        onPlayNow = { viewModel.selectSong(it) },
                        onQueue = { viewModel.addToQueue(it) },
                        onSaveOffline = { viewModel.downloadSongOffline(it) },
                        onAddToPlaylist = {
                            activePlaylistForSongAdd = it
                            showAddSongToPlaylistSheet = true
                        }
                    )
                    1 -> LibraryTabContent(
                        playlists = playlists,
                        offlineSongs = offlineSongs,
                        downloadingSongs = downloadingSongs,
                        onPlaySong = { viewModel.selectSong(it) },
                        onDeletePlaylist = { viewModel.deletePlaylist(it) },
                        onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                        activePlaylist = activePlaylist,
                        playlistSongs = playlistSongs,
                        onPlaylistSelected = { viewModel.loadPlaylistSongs(it) },
                        onBackToPlaylists = { viewModel.loadPlaylistSongs(Playlist(id = 0, name = "")) }, // clear
                        onRemoveSongFromPlaylist = { sId ->
                            activePlaylist?.id?.let { pId ->
                                viewModel.removeSongFromPlaylist(pId, sId)
                            }
                        }
                    )
                    2 -> PartyHubTabContent(
                        currentQueue = currentQueue,
                        micEnabled = micEnabled,
                        onToggleMic = {
                            if (micEnabled) {
                                viewModel.toggleMicrophone(context)
                            } else {
                                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onPlayNext = { viewModel.playNextQueue() },
                        onRemoveFromQueue = { viewModel.removeFromQueue(it) },
                        viewModel = viewModel
                    )
                }
            }
        }

        // Active Player Screen overlay (Fades in if there is an activeSong playing)
        AnimatedVisibility(
            visible = activeSong != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            activeSong?.let { song ->
                KaraokeStage(
                    song = song,
                    viewModel = viewModel,
                    onClose = { viewModel.selectSong(Song(title = "", artist = "", youtubeVideoId = null)) } // Clear active song
                )
            }
        }

        // Create Playlist Dialogue
        if (showCreatePlaylistDialog) {
            AlertDialog(
                onDismissRequest = { showCreatePlaylistDialog = false },
                title = { Text("Create Karaoke Playlist", color = NeonCyan, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = playlistNameInput,
                            onValueChange = { playlistNameInput = it },
                            label = { Text("Playlist Name") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = Color.White.copy(0.3f)
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("playlist_name_field")
                        )
                        OutlinedTextField(
                            value = playlistDescInput,
                            onValueChange = { playlistDescInput = it },
                            label = { Text("Description (Optional)") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = Color.White.copy(0.3f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        onClick = {
                            if (playlistNameInput.isNotBlank()) {
                                viewModel.createPlaylist(playlistNameInput, playlistDescInput)
                                playlistNameInput = ""
                                playlistDescInput = ""
                                showCreatePlaylistDialog = false
                            }
                        },
                        modifier = Modifier.testTag("playlist_confirm_button")
                    ) {
                        Text("Create", color = Color.Black)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCreatePlaylistDialog = false }) {
                        Text("Cancel", color = Color.White)
                    }
                }
            )
        }

        // Add Song to Playlist Bottom Sheet / Dialog fallback
        if (showAddSongToPlaylistSheet && activePlaylistForSongAdd != null) {
            AlertDialog(
                onDismissRequest = { showAddSongToPlaylistSheet = false },
                title = { Text("Add Song to Playlist", color = NeonCyan) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (playlists.isEmpty()) {
                            Text("You haven't created any playlists yet.", color = Color.White.copy(0.7f))
                        } else {
                            Text("Select playlist for: ${activePlaylistForSongAdd?.title}", color = Color.White.copy(0.8f))
                            LazyColumn(
                                modifier = Modifier.height(200.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(playlists) { playlist ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable {
                                                viewModel.addSongToPlaylist(playlist.id, activePlaylistForSongAdd!!)
                                                showAddSongToPlaylistSheet = false
                                                activePlaylistForSongAdd = null
                                            }
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(playlist.name, color = Color.White, fontWeight = FontWeight.Bold)
                                        Icon(Icons.Filled.Add, contentDescription = "Add to Playlist", tint = NeonCyan)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAddSongToPlaylistSheet = false }) {
                        Text("Close", color = NeonCyan)
                    }
                }
            )
        }
    }
}

@Composable
fun HeaderBlock(
    micEnabled: Boolean,
    onMicToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp, 24.dp, 16.dp, 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "KARAOKE PLAYER",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = NeonPink,
                modifier = Modifier.testTag("app_headline")
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(if (micEnabled) NeonCyan else Color.Gray, CircleShape)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (micEnabled) "STAGE MC ACTIVE" else "STUDIO OFFLINE",
                    fontSize = 11.sp,
                    color = if (micEnabled) NeonCyan else Color.White.copy(0.4f),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Live Mic Quick Toggle Control
        IconButton(
            onClick = onMicToggle,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (micEnabled) NeonPink else MaterialTheme.colorScheme.surface)
                .border(2.dp, if (micEnabled) NeonPink else NeonCyan.copy(0.4f), CircleShape)
                .testTag("mic_toggle_header")
        ) {
            Icon(
                imageVector = if (micEnabled) Icons.Filled.Mic else Icons.Filled.MicOff,
                contentDescription = "Mic Toggle",
                tint = if (micEnabled) Color.White else NeonCyan
            )
        }
    }
}

@Composable
fun SearchTabContent(
    query: String,
    onQueryChanged: (String) -> Unit,
    songs: List<Song>,
    downloadingSongs: Map<String, Float>,
    onPlayNow: (Song) -> Unit,
    onQueue: (Song) -> Unit,
    onSaveOffline: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            placeholder = { Text("Search song title or artist...", color = Color.White.copy(0.5f)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search Icon", tint = NeonCyan) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChanged("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear Search", tint = Color.LightGray)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .testTag("search_text_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "KARAOKE SONGS",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(0.7f),
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (songs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = "No songs found",
                        modifier = Modifier.size(64.dp),
                        tint = Color.White.copy(0.3f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No direct matches found.", color = Color.White.copy(0.5f))
                    Text("Type a query above to search Youtube", color = NeonCyan.copy(0.7f), fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(songs) { song ->
                    val isDownloading = downloadingSongs.containsKey(song.youtubeVideoId)
                    val progress = downloadingSongs[song.youtubeVideoId] ?: 0f

                    SongCardItem(
                        song = song,
                        isDownloading = isDownloading,
                        downloadProgress = progress,
                        onPlayNow = { onPlayNow(song) },
                        onQueue = { onQueue(song) },
                        onDownload = { onSaveOffline(song) },
                        onAddToPlaylist = { onAddToPlaylist(song) }
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryTabContent(
    playlists: List<Playlist>,
    offlineSongs: List<Song>,
    downloadingSongs: Map<String, Float>,
    onPlaySong: (Song) -> Unit,
    onDeletePlaylist: (Int) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    activePlaylist: Playlist?,
    playlistSongs: List<Song>,
    onPlaylistSelected: (Playlist) -> Unit,
    onBackToPlaylists: () -> Unit,
    onRemoveSongFromPlaylist: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        if (activePlaylist != null && activePlaylist.id > 0) {
            // View Songs in specific Playlist
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                IconButton(onClick = onBackToPlaylists) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = NeonCyan)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        activePlaylist.name,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    activePlaylist.description?.let {
                        Text(it, fontSize = 12.sp, color = Color.White.copy(0.5f))
                    }
                }
            }

            if (playlistSongs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("This playlist lacks songs. Search songs and save them here!", color = Color.White.copy(0.5f))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(playlistSongs) { song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onPlaySong(song) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = song.thumbnailUrl,
                                contentDescription = "Song Thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1.0f)) {
                                Text(song.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(song.artist, color = Color.White.copy(0.6f), fontSize = 12.sp)
                            }
                            IconButton(onClick = { onRemoveSongFromPlaylist(song.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = NeonPink)
                            }
                        }
                    }
                }
            }
        } else {
            // General Library View (List Playlists AND list of Offline backing tracks)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PLAYLISTS",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(0.7f),
                    letterSpacing = 1.sp
                )

                IconButton(
                    onClick = onCreatePlaylistClick,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(NeonCyan.copy(0.2f))
                        .testTag("create_playlist_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "New Playlist", tint = NeonCyan, modifier = Modifier.size(18.dp))
                }
            }

            if (playlists.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Text(
                            "Design Custom Playlists",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Organize sets for your karaoke nights.",
                            color = Color.White.copy(0.5f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(playlists) { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onPlaylistSelected(p) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.QueueMusic, contentDescription = "Playlist row", tint = NeonCyan)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(p.name, color = Color.White, fontWeight = FontWeight.Bold)
                                    p.description?.let {
                                        Text(it, color = Color.White.copy(0.5f), fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            }
                            IconButton(onClick = { onDeletePlaylist(p.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove Playlist", tint = NeonPink, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // OFFLINE SONGS BLOCK
            Text(
                text = "SAVED OFFLINE VIDEO PATHS",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(0.7f),
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (offlineSongs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.CloudDownload,
                            contentDescription = "No offline content",
                            modifier = Modifier.size(54.dp),
                            tint = Color.White.copy(0.2f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "No offline songs saved.",
                            color = Color.White.copy(0.5f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Tap 'Save Offline' on any YouTube result.",
                            color = Color.White.copy(0.4f),
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(offlineSongs) { song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onPlaySong(song) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = song.thumbnailUrl,
                                contentDescription = "Thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    song.artist,
                                    color = TextSecondaryColor,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Verified, contentDescription = "Offline ready", tint = NeonCyan, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("OFFLINE MP4 PATH SAVED", color = NeonCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            IconButton(
                                onClick = { onPlaySong(song) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(NeonCyan.copy(0.2f))
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Sing offline", tint = NeonCyan)
                            }
                        }
                    }
                }
            }
        }
    }
}

val TextSecondaryColor = SophisticatedTextSecondary

@Composable
fun PartyHubTabContent(
    currentQueue: List<Song>,
    micEnabled: Boolean,
    onToggleMic: () -> Unit,
    onPlayNext: () -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    viewModel: KaraokeViewModel
) {
    var singerNameInput by remember { mutableStateOf("") }
    var selectedSongToQueue by remember { mutableStateOf<Song?>(null) }
    var showSongSelectForQueue by remember { mutableStateOf(false) }

    val allSongs by viewModel.allSongs.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Microphone vocal box
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, NeonCyan.copy(0.3f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text("Voice Monitor & Tuning", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Connect headphones for optimal monitoring.", color = Color.White.copy(0.6f), fontSize = 11.sp)
                    }

                    Switch(
                        checked = micEnabled,
                        onCheckedChange = { onToggleMic() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = NeonPink
                        ),
                        modifier = Modifier.testTag("vocal_feedback_switch")
                    )
                }

                if (micEnabled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(0.1f))
                    ) {
                        // Flashing level loop animation
                        val pulse = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(Unit) {
                            while (true) {
                                pulse.animateTo(1f, animationSpec = androidx.compose.animation.core.spring())
                                pulse.animateTo(0.2f, animationSpec = androidx.compose.animation.core.spring())
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(pulse.value)
                                .background(Brush.horizontalGradient(listOf(NeonCyan, NeonPink)))
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Live Mic Audio amplifying directly to output...", color = NeonCyan, fontSize = 10.sp)
                }
            }
        }

        // Singer Manager Panel
        Text(
            text = "KARAOKE SINGER ROSTER QUEUE",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(0.7f),
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                OutlinedTextField(
                    value = singerNameInput,
                    onValueChange = { singerNameInput = it },
                    placeholder = { Text("Singer's Name (e.g. Host John)", color = Color.White.copy(0.4f)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(0.2f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("singer_name_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { showSongSelectForQueue = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.weight(1f).testTag("choose_song_to_queue")
                    ) {
                        Text(
                            text = selectedSongToQueue?.title ?: "Select Kara Song",
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        enabled = singerNameInput.isNotBlank() && selectedSongToQueue != null,
                        onClick = {
                            val songToSave = selectedSongToQueue!!.copy(
                                title = "${singerNameInput.trim()} singing: ${selectedSongToQueue!!.title}"
                            )
                            viewModel.addToQueue(songToSave)
                            singerNameInput = ""
                            selectedSongToQueue = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonPink,
                            disabledContainerColor = NeonPink.copy(0.3f)
                        ),
                        modifier = Modifier.testTag("add_singer_to_queue")
                    ) {
                        Text("Queue Up", color = Color.White)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Upcoming Queued Singers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("UPCOMING PERFORMANCE LINEUP", color = Color.White.copy(0.5f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (currentQueue.isNotEmpty()) {
                TextButton(onClick = onPlayNext, modifier = Modifier.testTag("play_next_queue_button")) {
                    Text("Skip / Next Up", color = NeonCyan, fontSize = 12.sp)
                }
            }
        }

        if (currentQueue.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text("No performers queued. Add a singer above!", color = Color.White.copy(0.4f))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(currentQueue) { queuedSong ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(NeonGold.copy(0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Star, contentDescription = "Singer queue item", tint = NeonGold, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = queuedSong.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Song by ${queuedSong.artist}",
                                    color = Color.White.copy(0.5f),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        IconButton(onClick = { onRemoveFromQueue(queuedSong.id) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove singer", tint = Color.LightGray)
                        }
                    }
                }
            }
        }
    }

    // Song Selection Dialog for Queue Addition
    if (showSongSelectForQueue) {
        AlertDialog(
            onDismissRequest = { showSongSelectForQueue = false },
            title = { Text("Choose a Karaoke Song", color = NeonCyan) },
            text = {
                Column {
                    if (allSongs.isEmpty()) {
                        Text("Search songs on the Search tab first so they get loaded here!", color = Color.White.copy(0.5f))
                    } else {
                        LazyColumn(
                            modifier = Modifier.height(300.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(allSongs) { song ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedSongToQueue = song
                                            showSongSelectForQueue = false
                                        },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = song.thumbnailUrl,
                                            contentDescription = "Thumbnail",
                                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(song.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                            Text(song.artist, color = Color.White.copy(0.6f), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSongSelectForQueue = false }) {
                    Text("Back", color = NeonCyan)
                }
            }
        )
    }
}

@Composable
fun SongCardItem(
    song: Song,
    isDownloading: Boolean,
    downloadProgress: Float,
    onPlayNow: () -> Unit,
    onQueue: () -> Unit,
    onDownload: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SophisticatedItemBg),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SophisticatedOutline.copy(alpha = 0.2f))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Video thumbnail display
                Box {
                    AsyncImage(
                        model = song.thumbnailUrl,
                        contentDescription = song.title,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                    // If local, show saved badge
                    if (song.isOffline) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .background(Color.Black.copy(0.7f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("OFFLINE", color = NeonCyan, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1.0f)) {
                    Text(
                        text = song.title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        color = TextSecondaryColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Buttons/Quick actions
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onPlayNow,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPink),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp).testTag("sing_now_button_${song.id}")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Sing", modifier = Modifier.size(12.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sing", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        IconButton(
                            onClick = onQueue,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("enqueue_button_${song.id}")
                        ) {
                            Icon(Icons.Filled.PlaylistAdd, contentDescription = "Queue Song", tint = NeonCyan, modifier = Modifier.size(14.dp))
                        }

                        IconButton(
                            onClick = onAddToPlaylist,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Icon(Icons.Filled.Favorite, contentDescription = "Heart playlist", tint = NeonGold, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // Download/Saved Indicator trigger button
                if (isDownloading) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier.size(32.dp),
                            color = NeonCyan,
                            strokeWidth = 3.dp,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${(downloadProgress * 100).toInt()}%", fontSize = 8.sp, color = NeonCyan)
                    }
                } else if (!song.isOffline) {
                    IconButton(
                        onClick = onDownload,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("download_button_${song.id}")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = "Download Offline", tint = Color.LightGray)
                    }
                } else {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "Saved Ready",
                        tint = NeonCyan,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(24.dp)
                    )
                }
            }
        }
    }
}

// Highly Synchronized Live Stage Interface
@Composable
fun KaraokeStage(
    song: Song,
    viewModel: KaraokeViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(true) }
    var runningTimeMs by remember { mutableStateOf(0) }
    val lyricLines = remember(song.lyrics) { parseLyrics(song.lyrics) }
    
    // Auto incremental time slider simulation (if online YouTube, we count manually)
    LaunchedEffect(isPlaying, song.isOffline) {
        if (isPlaying && !song.isOffline) {
            while (true) {
                delay(200)
                runningTimeMs += 200
            }
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SophisticatedBackground)
                    .padding(16.dp, 36.dp, 16.dp, 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_stage_button")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close Player", tint = Color.White)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("LIVE STAGE PERFORMANCE", fontSize = 11.sp, color = NeonPink, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(song.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                IconButton(
                    onClick = {
                        isPlaying = !isPlaying
                    }
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Playback Control",
                        tint = NeonCyan
                    )
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(SophisticatedBackground)
        ) {
            // Player container block
            if (song.isOffline && song.localPath != null) {
                // Offline Local Video Player using built-in Android-native VideoView 100% reliably
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { context ->
                            VideoView(context).apply {
                                setVideoURI(Uri.parse(song.localPath))
                                val mediaController = MediaController(context)
                                mediaController.setAnchorView(this)
                                setMediaController(mediaController)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    if (isPlaying) {
                                        start()
                                    }
                                }
                            }
                        },
                        update = { view ->
                            if (isPlaying) {
                                if (!view.isPlaying) view.start()
                            } else {
                                if (view.isPlaying) view.pause()
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Track position real-time updates for lyrics
                    LaunchedEffect(isPlaying) {
                        while (isPlaying) {
                            // Find the first VideoView inside parent or we can simply query the layout
                            delay(250)
                        }
                    }
                }
            } else {
                // Online WebView YouTube stream player
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    ) {
                        YouTubeWebPlayer(
                            videoId = song.youtubeVideoId ?: "fJ9rUzIMcZQ",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Playback issues? Try external player:",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Button(
                            onClick = {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://www.youtube.com/watch?v=${song.youtubeVideoId ?: "fJ9rUzIMcZQ"}")
                                )
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SophisticatedSurfaceVariant,
                                contentColor = NeonCyan
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = "Open in YT",
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Open YouTube",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Real-Time Pitch, Vocal, and Sync panel
            TimeSliderAndTuning(
                currentTimeMs = runningTimeMs,
                onTimeChange = { runningTimeMs = it },
                song = song,
                viewModel = viewModel
            )

            // Dynamic Scrollable Scrolling Lyrics Display
            LyricsDisplayPane(
                lyricLines = lyricLines,
                currentTimeMs = runningTimeMs,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeWebPlayer(videoId: String, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.javaScriptEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36"
                webChromeClient = WebChromeClient()
                requestFocus()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                        return false
                    }
                }
                
                // Embed HTML with IFrame YouTube API
                val html = """
                    <!DOCTYPE html>
                    <html>
                    <head>
                        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
                        <style>
                            body, html { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
                            iframe { border: none; width: 100%; height: 100%; }
                        </style>
                    </head>
                    <body>
                        <div id="player"></div>
                        <script>
                            var tag = document.createElement('script');
                            tag.src = "https://www.youtube.com/iframe_api";
                            var firstScriptTag = document.getElementsByTagName('script')[0];
                            firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

                            var player;
                            function onYouTubeIframeAPIReady() {
                                player = new YT.Player('player', {
                                    height: '100%',
                                    width: '100%',
                                    videoId: '$videoId',
                                    playerVars: {
                                        'playsinline': 1,
                                        'autoplay': 1,
                                        'controls': 1,
                                        'rel': 0,
                                        'modestbranding': 1
                                    },
                                    events: {
                                        'onReady': onPlayerReady
                                    }
                                });
                            }
                            function onPlayerReady(event) {
                                event.target.unMute();
                                event.target.setVolume(100);
                                event.target.playVideo();
                            }
                        </script>
                    </body>
                    </html>
                """.trimIndent()
                loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null)
            }
        },
        modifier = modifier
    )
}

@Composable
fun TimeSliderAndTuning(
    currentTimeMs: Int,
    onTimeChange: (Int) -> Unit,
    song: Song,
    viewModel: KaraokeViewModel
) {
    val micEnabled by viewModel.micEnabled.collectAsState()
    val totalEstimatedDurationMs = 180000 // default 3 mins

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(0.04f))
            .padding(16.dp, 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val currentSec = currentTimeMs / 1000
            val totalSec = totalEstimatedDurationMs / 1000
            Text(
                text = String.format("%02d:%02d", currentSec / 60, currentSec % 60),
                color = NeonCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Slider(
                value = currentTimeMs.toFloat(),
                onValueChange = { onTimeChange(it.toInt()) },
                valueRange = 0f..totalEstimatedDurationMs.toFloat(),
                colors = SliderDefaults.colors(
                    activeTrackColor = NeonPink,
                    inactiveTrackColor = Color.White.copy(0.1f),
                    thumbColor = NeonCyan
                ),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )

            Text(
                text = String.format("%02d:%02d", totalSec / 60, totalSec % 60),
                color = Color.White.copy(0.6f),
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Vocal level indicator controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (micEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeMute,
                    contentDescription = "Vocals Feedback",
                    tint = if (micEnabled) NeonPink else Color.Gray,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (micEnabled) "STAGE MONITOR VOLUME: MAX" else "VOCALS AMPLIFIER: OFF",
                    fontSize = 10.sp,
                    color = if (micEnabled) NeonPink else Color.LightGray,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .border(1.dp, NeonCyan.copy(0.3f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (song.isOffline) "AUDIO QUALITY: LOCAL (Lossless)" else "AUDIO QUALITY: ONLINE HD",
                    color = NeonCyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// Dedicated Lyrics highlighting display element
@Composable
fun LyricsDisplayPane(
    lyricLines: List<LyricLine>,
    currentTimeMs: Int,
    modifier: Modifier = Modifier
) {
    if (lyricLines.isEmpty()) {
        Box(
            modifier = modifier.padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Streaming audio overlay lyrics guide...",
                color = Color.White.copy(0.4f),
                textAlign = TextAlign.Center
            )
        }
        return
    }

    // Find the currently active lyric line
    val activeLineIndex = lyricLines.indexOfLast { currentTimeMs >= it.timestampMs }
    val displayIndex = if (activeLineIndex != -1) activeLineIndex else 0

    LazyColumn(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        items(lyricLines.size) { index ->
            val line = lyricLines[index]
            val isActive = index == displayIndex
            val isPast = index < displayIndex

            val scaleSize = if (isActive) 22.sp else 16.sp
            val textColor = when {
                isActive -> NeonPink
                isPast -> Color.White.copy(0.25f)
                else -> Color.White.copy(0.7f)
            }
            val textGlow = if (isActive) FontWeight.ExtraBold else FontWeight.Medium

            Text(
                text = line.text,
                color = textColor,
                fontSize = scaleSize,
                fontWeight = textGlow,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            )
        }
    }
}

// Helper to parse Lyrics
data class LyricLine(val timestampMs: Int, val text: String)

fun parseLyrics(lyrics: String?): List<LyricLine> {
    if (lyrics.isNullOrBlank()) return emptyList()
    val rawLines = lyrics.split("\n")
    val list = mutableListOf<LyricLine>()
    val pattern = Pattern.compile("\\[(\\d+):(\\d+)\\](.*)")
    
    for (line in rawLines) {
        val matcher = pattern.matcher(line.trim())
        if (matcher.find()) {
            val mins = matcher.group(1)?.toIntOrNull() ?: 0
            val secs = matcher.group(2)?.toIntOrNull() ?: 0
            val text = matcher.group(3)?.trim() ?: ""
            val totalMs = (mins * 60 + secs) * 1000
            list.add(LyricLine(totalMs, text))
        } else if (line.isNotBlank()) {
            list.add(LyricLine(0, line.trim()))
        }
    }
    return list.sortedBy { it.timestampMs }
}
