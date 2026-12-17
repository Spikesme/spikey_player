package com.skriptforge.spikeyplayer.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.skriptforge.spikeyplayer.model.PlaybackContext
import com.skriptforge.spikeyplayer.model.Playlist
import com.skriptforge.spikeyplayer.model.Song
import com.skriptforge.spikeyplayer.model.RadioStation
import com.skriptforge.spikeyplayer.model.folderPath
import com.skriptforge.spikeyplayer.model.isRadio
import com.skriptforge.spikeyplayer.data.radio.RadioCountry
import com.skriptforge.spikeyplayer.data.radio.RadioTag
import androidx.media3.common.Player

import androidx.compose.ui.res.stringResource
import com.skriptforge.spikeyplayer.R
import com.skriptforge.spikeyplayer.playback.AudioEffectSettings
import com.skriptforge.spikeyplayer.playback.AudioEffectsInfo
import com.skriptforge.spikeyplayer.playback.EqPreset

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicPlayerScreen(
    songs: List<Song>,
    playlists: List<Playlist>,
    currentSong: Song?,
    playbackContext: PlaybackContext?,
    isPlaying: Boolean,
    favorites: Set<Long>,
    shuffleMode: Boolean,
    repeatMode: Int,
    onSongClick: (Song) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onAddSongToPlaylist: (String, Long) -> Unit,
    onRemoveSongFromPlaylist: (String, Long) -> Unit,
    onPlayPlaylist: (Playlist, Song?) -> Unit,
    onPlayFavorites: (Song?) -> Unit,
    onPlayArtist: (String, Song) -> Unit,
    onPlayFolder: (String) -> Unit,
    playbackProgress: Float,
    onSeek: (Float) -> Unit,
    currentLanguage: String,
    onSetLanguage: (String) -> Unit,
    onDeletePlaylists: (Set<String>) -> Unit,
    isSleepTimerActive: Boolean = false,
    sleepTimerRemaining: Long = 0,
    onSetSleepTimer: (Int, Int) -> Unit = { _, _ -> },
    onCancelSleepTimer: () -> Unit = {},
    radioStations: List<RadioStation> = emptyList(),
    radioFavorites: Set<RadioStation> = emptySet(),
    radioCountries: List<RadioCountry> = emptyList(),
    radioTags: List<RadioTag> = emptyList(),
    selectedRadioCountry: String? = null,
    selectedRadioTag: String? = null,
    onSearchRadio: (String?, String?, String?) -> Unit = { _, _, _ -> },
    onPlayRadio: (RadioStation) -> Unit = {},
    onToggleRadioFavorite: (RadioStation) -> Unit = {},
    onSettingsClosed: () -> Unit = {},
    audioEffects: AudioEffectSettings = AudioEffectSettings(),
    audioEffectsInfo: AudioEffectsInfo? = null,
    onSetAudioEffectsEnabled: (Boolean) -> Unit = {},
    onSelectEqPreset: (EqPreset) -> Unit = {},
    onSetEqBandLevel: (Int, Int) -> Unit = { _, _ -> },
    onSetBassBoost: (Int) -> Unit = {},
    onSetVirtualizer: (Int) -> Unit = {},
    onResetAudioEffects: () -> Unit = {},
    settingsExtraContent: @Composable () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.tab_songs),
        stringResource(R.string.tab_favorites),
        stringResource(R.string.tab_playlists),
        stringResource(R.string.tab_artists),
        stringResource(R.string.tab_webradio),
        stringResource(R.string.tab_folders)
    )
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf<Song?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showDeletePlaylistDialog by remember { mutableStateOf<Set<String>?>(null) }
    // Nur die ID wird gespeichert (überlebt Drehen, Nachtmodus, Auto-Modus); die Playlist kommt immer aktuell aus [playlists]
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPlaylist = selectedPlaylistId?.let { id -> playlists.find { it.id == id } }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var artistSearchQuery by rememberSaveable { mutableStateOf("") }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showAudioEffectsSheet by remember { mutableStateOf(false) }

    val selectedPlaylists = remember { mutableStateOf(setOf<String>()) }
    val isSelectionMode = selectedPlaylists.value.isNotEmpty()

    Scaffold(
        bottomBar = {
            Column {
                if (currentSong != null) {
                    MiniPlayer(
                        song = currentSong,
                        contextLabel = playbackContext?.label(),
                        isPlaying = isPlaying,
                        shuffleMode = shuffleMode,
                        repeatMode = repeatMode,
                        progress = playbackProgress,
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onToggleShuffle = onToggleShuffle,
                        onToggleRepeat = onToggleRepeat,
                        onSeek = onSeek,
                        isSleepTimerActive = isSleepTimerActive,
                        onSleepTimerClick = { showSleepTimerDialog = true },
                        isAudioEffectsAvailable = audioEffectsInfo?.isAvailable == true,
                        isAudioEffectsActive = audioEffects.enabled,
                        onAudioEffectsClick = { showAudioEffectsSheet = true }
                    )
                }
                NavigationBar(
                    containerColor = Color.Black,
                    contentColor = Color.White
                ) {
                    tabs.forEachIndexed { index, title ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { 
                                selectedTab = index
                                selectedPlaylistId = null
                            },
                            icon = {
                                Icon(
                                    imageVector = when (index) {
                                        0 -> Icons.Default.MusicNote
                                        1 -> Icons.Default.Favorite
                                        2 -> Icons.AutoMirrored.Filled.PlaylistPlay
                                        3 -> Icons.Default.Person
                                        4 -> Icons.Default.Radio
                                        else -> Icons.Default.Folder
                                    },
                                    contentDescription = title
                                )
                            },
                            label = { 
                                Text(
                                    text = title,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Visible
                                ) 
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = Color.Gray,
                                unselectedTextColor = Color.Gray,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (selectedTab == 2 && selectedPlaylist == null) {
                FloatingActionButton(
                    onClick = { showCreatePlaylistDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.create_playlist))
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedPlaylist != null) {
                    IconButton(onClick = { selectedPlaylistId = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_button), tint = Color.White)
                    }
                }
                Text(
                    text = selectedPlaylist?.name ?: tabs[selectedTab],
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                
                if (selectedTab == 1 && songs.any { favorites.contains(it.id) }) {
                    IconButton(onClick = { onPlayFavorites(null) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.play_all), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                
                if (selectedPlaylist != null) {
                    IconButton(onClick = { onPlayPlaylist(selectedPlaylist, null) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.play_all), tint = MaterialTheme.colorScheme.primary)
                    }
                }

                if (isSelectionMode && selectedTab == 2) {
                    IconButton(onClick = { showDeletePlaylistDialog = selectedPlaylists.value }) {
                        Icon(Icons.Default.Delete, contentDescription = "Löschen", tint = Color.Red)
                    }
                    IconButton(onClick = { selectedPlaylists.value = emptySet() }) {
                        Icon(Icons.Default.Close, contentDescription = "Abbrechen", tint = Color.White)
                    }
                }

                IconButton(onClick = { showSettingsDialog = true }) {
                    Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings), tint = Color.Gray)
                }
            }
            
            when (selectedTab) {
                0 -> { // All Songs
                    Column {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            placeholder = { Text(stringResource(R.string.search_placeholder), color = Color.Gray) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.delete_button), tint = Color.Gray)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.Gray
                            )
                        )
                        
                        val filteredSongs = remember(songs, searchQuery) {
                            songs.filter {
                                it.title.contains(searchQuery, ignoreCase = true) ||
                                it.artist.contains(searchQuery, ignoreCase = true)
                            }
                        }

                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(filteredSongs, key = { it.id }) { song ->
                                SongItem(
                                    song = song,
                                    isFavorite = favorites.contains(song.id),
                                    onSongClick = { onSongClick(song) },
                                    onToggleFavorite = { onToggleFavorite(song.id) },
                                    onAddToPlaylist = { showAddToPlaylistDialog = song }
                                )
                            }
                        }
                    }
                }
                1 -> { // Favorites
                    val favoriteSongs = remember(songs, favorites) { songs.filter { favorites.contains(it.id) } }
                    if (favoriteSongs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.no_favorites), color = Color.Gray)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(favoriteSongs, key = { it.id }) { song ->
                                SongItem(
                                    song = song,
                                    isFavorite = true,
                                    onSongClick = { 
                                        // Play favorites starting from this song
                                        onPlayFavorites(song) 
                                    },
                                    onToggleFavorite = { onToggleFavorite(song.id) },
                                    onAddToPlaylist = { showAddToPlaylistDialog = song }
                                )
                            }
                        }
                    }
                }
                2 -> { // Playlists
                    if (selectedPlaylist == null) {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(playlists, key = { it.id }) { playlist ->
                                val isSelected = selectedPlaylists.value.contains(playlist.id)
                                ListItem(
                                    headlineContent = { Text(playlist.name, color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White) },
                                    supportingContent = { Text(stringResource(R.string.songs_count, playlist.songIds.size), color = Color.Gray) },
                                    leadingContent = { 
                                        if (isSelected) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        } else {
                                            Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null, tint = Color.Gray)
                                        }
                                    },
                                    modifier = Modifier
                                        .combinedClickable(
                                            onClick = {
                                                if (isSelectionMode) {
                                                    if (isSelected) {
                                                        selectedPlaylists.value -= playlist.id
                                                    } else {
                                                        selectedPlaylists.value += playlist.id
                                                    }
                                                } else {
                                                    selectedPlaylistId = playlist.id
                                                }
                                            },
                                            onLongClick = {
                                                selectedPlaylists.value += playlist.id
                                            }
                                        ),
                                    colors = ListItemDefaults.colors(
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent
                                    )
                                )
                            }
                        }
                    } else {
                        val currentPlaylist = selectedPlaylist
                        val playlistSongs = remember(songs, currentPlaylist) {
                            val ids = currentPlaylist.songIds.toSet()
                            songs.filter { it.id in ids }
                        }

                        if (playlistSongs.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.empty_playlist), color = Color.Gray)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(playlistSongs, key = { it.id }) { song ->
                                    SongItem(
                                        song = song,
                                        isFavorite = favorites.contains(song.id),
                                        onSongClick = { onPlayPlaylist(currentPlaylist, song) },
                                        onToggleFavorite = { onToggleFavorite(song.id) },
                                        onAddToPlaylist = { showAddToPlaylistDialog = song },
                                        onRemoveFromPlaylist = { onRemoveSongFromPlaylist(currentPlaylist.id, song.id) }
                                    )
                                }
                            }
                        }
                    }
                }
                3 -> { // Artists
                    Column {
                        OutlinedTextField(
                            value = artistSearchQuery,
                            onValueChange = { artistSearchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            placeholder = { Text(stringResource(R.string.search_artists_placeholder), color = Color.Gray) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                            trailingIcon = {
                                if (artistSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { artistSearchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.delete_button), tint = Color.Gray)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.Gray
                            )
                        )

                        val groupedByArtist = remember(songs, artistSearchQuery) {
                            songs.filter {
                                it.artist.contains(artistSearchQuery, ignoreCase = true) ||
                                it.title.contains(artistSearchQuery, ignoreCase = true)
                            }.groupBy { it.artist }.toList()
                                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.first })
                        }

                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            groupedByArtist.forEach { (artist, artistSongs) ->
                                stickyHeader(key = "artist_$artist") {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.95f)
                                    ) {
                                        Text(
                                            text = artist.ifBlank { stringResource(R.string.unknown_artist) },
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                        )
                                    }
                                }
                                items(artistSongs, key = { it.id }) { song ->
                                    SongItem(
                                        song = song,
                                        isFavorite = favorites.contains(song.id),
                                        onSongClick = { onPlayArtist(artist, song) },
                                        onToggleFavorite = { onToggleFavorite(song.id) },
                                        onAddToPlaylist = { showAddToPlaylistDialog = song }
                                    )
                                }
                            }
                        }
                    }
                }
                4 -> { // Web Radio
                    RadioBrowserScreen(
                        stations = radioStations,
                        favorites = radioFavorites,
                        countries = radioCountries,
                        tags = radioTags,
                        selectedCountry = selectedRadioCountry,
                        selectedTag = selectedRadioTag,
                        onSearch = onSearchRadio,
                        onStationClick = onPlayRadio,
                        onToggleFavorite = onToggleRadioFavorite
                    )
                }
                5 -> { // Folders
                    FolderList(songs, onPlayFolder)
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        var playlistName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text(stringResource(R.string.new_playlist_title)) },
            text = {
                TextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    placeholder = { Text(stringResource(R.string.playlist_name_hint)) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (playlistName.isNotBlank()) {
                        onCreatePlaylist(playlistName)
                        showCreatePlaylistDialog = false
                    }
                }) { Text(stringResource(R.string.create_button)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text(stringResource(R.string.cancel_button)) }
            }
        )
    }

    showAddToPlaylistDialog?.let { song ->
        AlertDialog(
            onDismissRequest = { showAddToPlaylistDialog = null },
            title = { Text(stringResource(R.string.add_to_playlist)) },
            text = {
                if (playlists.isEmpty()) {
                    Text(stringResource(R.string.no_playlists_message), color = Color.Gray)
                } else {
                    LazyColumn {
                        items(playlists) { playlist ->
                            ListItem(
                                headlineContent = { Text(playlist.name) },
                                modifier = Modifier.clickable {
                                    onAddSongToPlaylist(playlist.id, song.id)
                                    showAddToPlaylistDialog = null
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddToPlaylistDialog = null }) { Text(stringResource(R.string.close_button)) }
            }
        )
    }

    if (showSettingsDialog) {
        val closeSettings = {
            showSettingsDialog = false
            onSettingsClosed()
        }
        AlertDialog(
            onDismissRequest = closeSettings,
            title = { Text(stringResource(R.string.settings)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium, color = Color.Gray)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetLanguage("de") }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentLanguage == "de",
                            onClick = { onSetLanguage("de") }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.language_german), color = Color.White)
                    }
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetLanguage("en") }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentLanguage == "en",
                            onClick = { onSetLanguage("en") }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.language_english), color = Color.White)
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    settingsExtraContent()
                }
            },
            confirmButton = {
                TextButton(onClick = closeSettings) { Text(stringResource(R.string.close_button)) }
            }
        )
    }

    showDeletePlaylistDialog?.let { ids ->
        AlertDialog(
            onDismissRequest = { showDeletePlaylistDialog = null },
            title = { Text(stringResource(R.string.delete_playlist_title)) },
            text = { Text(stringResource(R.string.delete_playlist_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylists(ids)
                        selectedPlaylists.value = emptySet()
                        showDeletePlaylistDialog = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                ) { Text(stringResource(R.string.delete_button_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePlaylistDialog = null }) { Text(stringResource(R.string.cancel_button)) }
            }
        )
    }

    if (showAudioEffectsSheet && audioEffectsInfo != null) {
        AudioEffectsSheet(
            settings = audioEffects,
            info = audioEffectsInfo,
            onDismiss = { showAudioEffectsSheet = false },
            onSetEnabled = onSetAudioEffectsEnabled,
            onSelectPreset = onSelectEqPreset,
            onSetBandLevel = onSetEqBandLevel,
            onSetBassBoost = onSetBassBoost,
            onSetVirtualizer = onSetVirtualizer,
            onReset = onResetAudioEffects
        )
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            onDismiss = { showSleepTimerDialog = false },
            onConfirm = { h, m ->
                onSetSleepTimer(h, m)
                showSleepTimerDialog = false
            },
            onCancelTimer = {
                onCancelSleepTimer()
                showSleepTimerDialog = false
            },
            isActive = isSleepTimerActive
        )
    }
}

@Composable
fun SleepTimerDialog(
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
    onCancelTimer: () -> Unit,
    isActive: Boolean
) {
    var selectedHours by remember { mutableIntStateOf(0) }
    var selectedMinutes by remember { mutableIntStateOf(30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sleep_timer)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (isActive) {
                    Text(
                        stringResource(R.string.sleep_timer_active),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
                
                Row(
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Hours Column
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.hours), style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                        LazyColumn(horizontalAlignment = Alignment.CenterHorizontally) {
                            items(24) { hour ->
                                Text(
                                    text = hour.toString(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedHours = hour }
                                        .background(if (selectedHours == hour) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent)
                                        .padding(vertical = 8.dp),
                                    textAlign = TextAlign.Center,
                                    color = if (selectedHours == hour) MaterialTheme.colorScheme.primary else Color.White,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }

                    // Minutes Column
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.minutes), style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                        LazyColumn(horizontalAlignment = Alignment.CenterHorizontally) {
                            items(60) { minute ->
                                val minValue = minute + 1
                                Text(
                                    text = minValue.toString(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedMinutes = minValue }
                                        .background(if (selectedMinutes == minValue) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent)
                                        .padding(vertical = 8.dp),
                                    textAlign = TextAlign.Center,
                                    color = if (selectedMinutes == minValue) MaterialTheme.colorScheme.primary else Color.White,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(selectedHours, selectedMinutes)
            }) { Text(stringResource(R.string.confirm)) }
        },
        dismissButton = {
            Row {
                if (isActive) {
                    TextButton(onClick = onCancelTimer) {
                        Text(stringResource(R.string.cancel_timer), color = Color.Red)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_button)) }
            }
        }
    )
}

/** Anzeigename für den Abspielkontext im Mini-Player; null für Radio (dort steht der Sender bereits im Titel). */
@Composable
fun PlaybackContext.label(): String? = when (type) {
    PlaybackContext.Type.ALL -> stringResource(R.string.now_playing_all)
    PlaybackContext.Type.FAVORITES -> stringResource(R.string.now_playing_favorites)
    PlaybackContext.Type.PLAYLIST -> stringResource(R.string.now_playing_playlist, name.orEmpty())
    PlaybackContext.Type.ARTIST -> stringResource(R.string.now_playing_artist, name.orEmpty())
    PlaybackContext.Type.FOLDER -> stringResource(
        R.string.now_playing_folder,
        name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.internal_storage)
    )
    PlaybackContext.Type.RADIO -> null
}

@Composable
fun FolderList(songs: List<Song>, onPlayFolder: (String) -> Unit) {
    val folders = remember(songs) {
        songs.groupBy { it.folderPath }.toList()
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.first })
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        folders.forEach { (path, folderSongs) ->
            item(key = path) {
                val folderName = path.substringAfterLast("/").ifBlank { stringResource(R.string.internal_storage) }
                ListItem(
                    headlineContent = { Text(folderName, color = Color.White) },
                    supportingContent = { Text(stringResource(R.string.songs_count, folderSongs.size), color = Color.Gray) },
                    leadingContent = { Icon(Icons.Default.Folder, contentDescription = null, tint = Color.Gray) },
                    modifier = Modifier.clickable { onPlayFolder(path) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongItem(
    song: Song,
    isFavorite: Boolean,
    onSongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSongClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = song.albumArtUri,
            contentDescription = null,
            modifier = Modifier.size(50.dp).background(Color.DarkGray).clip(RoundedCornerShape(4.dp)),
            contentScale = ContentScale.Crop
        )
        
        Spacer(modifier = Modifier.width(12.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                color = Color.Gray,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        
        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = stringResource(R.string.tab_favorites),
                tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.Gray
            )
        }

        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.more_options), tint = Color.Gray)
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.add_to_playlist)) },
                    onClick = {
                        onAddToPlaylist()
                        showMenu = false
                    },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) }
                )
                if (onRemoveFromPlaylist != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.remove_from_playlist)) },
                        onClick = {
                            onRemoveFromPlaylist()
                            showMenu = false
                        },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red) }
                    )
                }
            }
        }
    }
}

@Composable
fun MiniPlayer(
    song: Song,
    contextLabel: String?,
    isPlaying: Boolean,
    shuffleMode: Boolean,
    repeatMode: Int,
    progress: Float,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSeek: (Float) -> Unit,
    isSleepTimerActive: Boolean = false,
    onSleepTimerClick: () -> Unit = {},
    isAudioEffectsAvailable: Boolean = false,
    isAudioEffectsActive: Boolean = false,
    onAudioEffectsClick: () -> Unit = {}
) {
    Surface(
        color = Color(0xFF1A1A1A),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .padding(horizontal = 8.dp)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            )
    ) {
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = song.albumArtUri,
                    contentDescription = null,
                    modifier = Modifier
                        .size(56.dp)
                        .background(Color.DarkGray)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                
                Spacer(modifier = Modifier.width(16.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (contextLabel != null) {
                        Text(
                            text = contextLabel,
                            color = Color.Gray,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled,
                        contentDescription = stringResource(R.string.play_pause),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            if (!song.isRadio) {
                Slider(
                    value = progress,
                    onValueChange = onSeek,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .padding(horizontal = 16.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.Gray.copy(alpha = 0.3f)
                    )
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = stringResource(R.string.shuffle),
                        tint = if (shuffleMode) MaterialTheme.colorScheme.primary else Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onToggleRepeat, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = stringResource(R.string.repeat),
                        tint = if (repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(12.dp))
                
                IconButton(onClick = onPrevious, modifier = Modifier.size(40.dp), enabled = !song.isRadio) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.skip_previous),
                        tint = if (!song.isRadio) Color.White else Color.Gray,
                        modifier = Modifier.size(28.dp)
                    )
                }
                
                IconButton(onClick = onNext, modifier = Modifier.size(40.dp), enabled = !song.isRadio) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.skip_next),
                        tint = if (!song.isRadio) Color.White else Color.Gray,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                if (isAudioEffectsAvailable) {
                    IconButton(onClick = onAudioEffectsClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.Equalizer,
                            contentDescription = stringResource(R.string.fx_title),
                            tint = if (isAudioEffectsActive) MaterialTheme.colorScheme.primary else Color.Gray,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(onClick = onSleepTimerClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = stringResource(R.string.sleep_timer),
                        tint = if (isSleepTimerActive) MaterialTheme.colorScheme.primary else Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
