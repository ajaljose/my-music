package com.example.musicplayer.ui.nowplaying

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.Song
import com.example.musicplayer.domain.util.MetadataCleaner
import com.example.musicplayer.playback.manager.MusicPlaybackManager
import com.example.musicplayer.ui.components.AddToPlaylistDialog
import com.example.musicplayer.ui.components.ArtworkImage
import com.example.musicplayer.ui.components.CreatePlaylistDialog
import com.example.musicplayer.ui.components.SleepTimerDialog
import com.example.musicplayer.ui.components.SongOptionsBottomSheet
import com.example.musicplayer.ui.components.WavyProgressBar
import com.example.musicplayer.ui.theme.AccentCyan
import com.example.musicplayer.ui.theme.AccentGold
import com.example.musicplayer.ui.theme.AccentPink
import com.example.musicplayer.ui.theme.BackgroundDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs

@Composable
fun NowPlayingScreen(
    playbackManager: MusicPlaybackManager,
    playlists: List<Playlist>,
    modifier: Modifier = Modifier,
    activeHiddenSites: Set<String> = emptySet(),
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddSongToPlaylist: (playlistId: Long, songId: Long) -> Unit,
    onCreatePlaylist: (name: String, songId: Long?) -> Unit
) {
    val context = LocalContext.current
    val playbackState by playbackManager.playbackState.collectAsState()
    val sleepTimerState by playbackManager.sleepTimerState.collectAsState()
    val rawCurrentSong = playbackState.currentSong
    val currentSong = remember(rawCurrentSong, activeHiddenSites) {
        rawCurrentSong?.let { MetadataCleaner.cleanSong(it, activeHiddenSites) }
    }

    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }

    var techDetails by remember { mutableStateOf<AudioTechDetails?>(null) }

    var prominentColorTarget by remember { mutableStateOf(Color(0xFF008B9E)) }
    val animatedProminentColor by animateColorAsState(
        targetValue = prominentColorTarget,
        animationSpec = tween(durationMillis = 600),
        label = "prominentColor"
    )

    LaunchedEffect(currentSong?.id) {
        if (currentSong != null) {
            val color = extractProminentColor(
                context = context,
                artworkUri = currentSong.albumArtUri,
                songUri = currentSong.contentUri,
                path = currentSong.path
            )
            prominentColorTarget = if (color != Color(0xFF1E1E24)) color else Color(0xFF008B9E)

            withContext(Dispatchers.IO) {
                val details = extractAudioTechDetails(context, currentSong)
                techDetails = details
            }
        } else {
            techDetails = null
        }
    }

    var dragOffset by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        if (currentSong == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No track playing",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.Gray
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Top Curved / Dome Background with Teal / Prominent Extracted Color
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(500.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val path = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(w, 0f)
                            lineTo(w, h * 0.62f)
                            quadraticTo(
                                w / 2f, h * 0.95f,
                                0f, h * 0.62f
                            )
                            close()
                        }
                        drawPath(path = path, color = animatedProminentColor)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top Bar overlay
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onClose) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Dismiss",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Text(
                                text = "Now Playing",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { showSleepTimerDialog = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = "Sleep Timer",
                                        tint = if (sleepTimerState.isActive) AccentGold else Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                IconButton(onClick = { showQueueSheet = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.QueueMusic,
                                        contentDescription = "Queue",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Large Album Art Box centered on the curve boundary
                        Box(
                            modifier = Modifier
                                .size(380.dp)
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            if (dragOffset < -80f) {
                                                playbackManager.skipToNext()
                                            } else if (dragOffset > 80f) {
                                                playbackManager.skipToPrevious()
                                            }
                                            dragOffset = 0f
                                        },
                                        onDragCancel = { dragOffset = 0f },
                                        onHorizontalDrag = { _, dragAmount ->
                                            dragOffset += dragAmount
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            ArtworkImage(
                                artworkUri = currentSong.albumArtUri,
                                songUri = currentSong.contentUri,
                                path = currentSong.path,
                                size = 380.dp,
                                shape = RoundedCornerShape(26.dp),
                                contentDescription = currentSong.title,
                                seed = currentSong.album,
                                modifier = Modifier
                                    .size(380.dp)
                                    .shadow(
                                        elevation = 28.dp,
                                        shape = RoundedCornerShape(26.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.5f),
                                        spotColor = Color.Black.copy(alpha = 0.65f)
                                    )
                                    .border(
                                        width = 1.5.dp,
                                        color = Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(26.dp)
                                    )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Song Title, Artist, Favorite & 3-Dots Options Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (currentSong.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (currentSong.isFavorite) AccentPink else Color(0xFF8E929E),
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = currentSong.title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (currentSong.album.isNotBlank()) "${currentSong.artist} - ${currentSong.album}" else currentSong.artist,
                            fontSize = 14.sp,
                            color = Color(0xFF8E929E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { showOptionsSheet = true },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Options",
                            tint = Color(0xFF8E929E),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Squiggly Wavy Progress Bar with Timestamps
                WavyProgressBar(
                    currentPositionMs = playbackState.currentPosition,
                    totalDurationMs = playbackState.totalDuration,
                    onSeek = { playbackManager.seekTo(it) },
                    activeColor = AccentGold,
                    inactiveColor = Color(0xFF383A42),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Playback Controls Row (Matching Screenshot)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Shuffle
                    IconButton(
                        onClick = { playbackManager.toggleShuffle() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playbackState.isShuffleEnabled) AccentGold else Color(0xFF8E929E),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Skip Previous
                    IconButton(
                        onClick = { playbackManager.skipToPrevious() },
                        modifier = Modifier.size(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    // Play/Pause Center Glowing Gold Button
                    Surface(
                        modifier = Modifier
                            .size(70.dp)
                            .shadow(16.dp, CircleShape, ambientColor = AccentGold, spotColor = AccentGold)
                            .clip(CircleShape),
                        color = AccentGold,
                        onClick = { playbackManager.playPause() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (playbackState.isLoading) {
                                CircularProgressIndicator(
                                    color = Color.Black,
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 3.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                    tint = Color.Black,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                    }

                    // Skip Next
                    IconButton(
                        onClick = { playbackManager.skipToNext() },
                        modifier = Modifier.size(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    // Repeat
                    IconButton(
                        onClick = { playbackManager.toggleRepeatMode() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        val icon = when (playbackState.repeatMode) {
                            RepeatMode.ONE -> Icons.Rounded.RepeatOne
                            else -> Icons.Rounded.Repeat
                        }
                        val tint = if (playbackState.repeatMode != RepeatMode.OFF) AccentGold else Color(0xFF8E929E)
                        Icon(
                            imageVector = icon,
                            contentDescription = "Repeat",
                            tint = tint,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Track Information Card (Matching Screenshot exactly)
                TrackInformationCard(
                    song = currentSong,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom-most Separate Audio Technical Details Section
                techDetails?.let { details ->
                    AudioTechDetailsSection(
                        details = details,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(110.dp))
            }
        }
    }

    if (showQueueSheet) {
        val cleanedQueue = remember(playbackState.queue, activeHiddenSites) {
            playbackState.queue.map { MetadataCleaner.cleanSong(it, activeHiddenSites) }
        }
        QueueBottomSheet(
            queue = cleanedQueue,
            currentIndex = playbackState.currentQueueIndex,
            onSongClick = { index ->
                playbackManager.skipToQueueItem(index)
            },
            onRemoveItem = { index ->
                playbackManager.removeFromQueue(index)
            },
            onClearQueue = {
                playbackManager.clearQueue()
            },
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            sleepTimerState = sleepTimerState,
            onSetTimerMinutes = { mins ->
                playbackManager.startSleepTimer(mins)
            },
            onSetTimerEndOfSong = {
                playbackManager.startSleepTimerEndCurrentSong()
            },
            onCancelTimer = {
                playbackManager.cancelSleepTimer()
            },
            onDismiss = { showSleepTimerDialog = false }
        )
    }

    if (showOptionsSheet && currentSong != null) {
        SongOptionsBottomSheet(
            song = currentSong,
            onPlayNext = { playbackManager.playNext(currentSong) },
            onAddToQueue = { playbackManager.addToQueue(currentSong) },
            onAddToPlaylist = {
                showOptionsSheet = false
                showAddToPlaylistDialog = true
            },
            onToggleFavorite = onToggleFavorite,
            onDismiss = { showOptionsSheet = false }
        )
    }

    if (showAddToPlaylistDialog && currentSong != null) {
        AddToPlaylistDialog(
            playlists = playlists,
            onPlaylistSelected = { playlist ->
                onAddSongToPlaylist(playlist.id, currentSong.id)
                showAddToPlaylistDialog = false
            },
            onCreateNewPlaylistClick = {
                showAddToPlaylistDialog = false
                showCreatePlaylistDialog = true
            },
            onDismiss = { showAddToPlaylistDialog = false }
        )
    }

    if (showCreatePlaylistDialog && currentSong != null) {
        CreatePlaylistDialog(
            onConfirm = { name ->
                onCreatePlaylist(name, currentSong.id)
                showCreatePlaylistDialog = false
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }
}

@Composable
private fun TrackInformationCard(
    song: Song,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color(0xFF22242B),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Track Information",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(16.dp))

            // TITLE
            TrackInfoRow(
                icon = Icons.Rounded.MusicNote,
                label = "TITLE",
                value = song.title
            )

            Spacer(modifier = Modifier.height(16.dp))

            // AUTHORS / ARTISTS
            TrackInfoRow(
                icon = Icons.Rounded.Person,
                label = "AUTHORS / ARTISTS",
                value = song.artist
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ALBUM
            TrackInfoRow(
                icon = Icons.Rounded.Album,
                label = "ALBUM",
                value = song.album.ifBlank { "Unknown Album" }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // YEAR RECORDED
            TrackInfoRow(
                icon = Icons.Rounded.CalendarToday,
                label = "YEAR RECORDED",
                value = if (song.year > 0) song.year.toString() else "Unknown Year"
            )

            Spacer(modifier = Modifier.height(16.dp))

            // COMPOSER
            TrackInfoRow(
                icon = Icons.Rounded.Edit,
                label = "COMPOSER",
                value = song.composer.ifBlank { "Unknown Composer" }
            )
        }
    }
}

@Composable
private fun TrackInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = CircleShape,
            color = Color(0xFF2B313C)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column {
            Text(
                text = label,
                fontSize = 11.sp,
                color = Color(0xFF8E929E),
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value.ifBlank { "Unknown" },
                fontSize = 15.sp,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class AudioTechDetails(
    val fileType: String,
    val bitrate: String,
    val sampleRate: String,
    val channels: String
)

@Composable
private fun AudioTechDetailsSection(
    details: AudioTechDetails,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color(0xFF22242B),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Audio Technical Details",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AudioTechInfoCell(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.MusicNote,
                        label = "FILE TYPE",
                        value = details.fileType,
                        accentColor = AccentCyan
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    AudioTechInfoCell(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Speed,
                        label = "BITRATE",
                        value = details.bitrate,
                        accentColor = AccentGold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AudioTechInfoCell(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.GraphicEq,
                        label = "SAMPLE RATE",
                        value = details.sampleRate,
                        accentColor = Color(0xFFC084FC)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    AudioTechInfoCell(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Speaker,
                        label = "AUDIO CHANNELS",
                        value = details.channels,
                        accentColor = AccentPink
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioTechInfoCell(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color
) {
    Surface(
        modifier = modifier,
        color = Color(0xFF1E2026),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.04f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.12f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = Color(0xFF8E929E),
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    fontSize = 13.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun extractAudioTechDetails(context: Context, song: Song): AudioTechDetails {
    var mimeType = song.mimeType
    var retrieverBitrateBps = 0
    var sampleRateHz = 0
    var channelCount = 0
    val ext = song.path.substringAfterLast('.', "").uppercase()

    val retriever = MediaMetadataRetriever()
    try {
        if (song.path.isNotBlank() && File(song.path).exists()) {
            retriever.setDataSource(song.path)
        } else if (song.contentUriString.isNotBlank()) {
            retriever.setDataSource(context, song.contentUri)
        }
        val brStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
        val srStr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
        } else {
            retriever.extractMetadata(38)
        }
        val mimeStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)

        brStr?.toIntOrNull()?.let { if (it > 0) retrieverBitrateBps = it }
        srStr?.toIntOrNull()?.let { if (it > 0) sampleRateHz = it }
        if (!mimeStr.isNullOrBlank()) mimeType = mimeStr
    } catch (_: Exception) {
    } finally {
        try { retriever.release() } catch (_: Exception) {}
    }

    val extractor = MediaExtractor()
    try {
        if (song.path.isNotBlank() && File(song.path).exists()) {
            extractor.setDataSource(song.path)
        } else if (song.contentUriString.isNotBlank()) {
            extractor.setDataSource(context, song.contentUri, null)
        }
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val trackMime = format.getString(android.media.MediaFormat.KEY_MIME) ?: ""
            if (trackMime.startsWith("audio/")) {
                if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
                if (sampleRateHz <= 0 && format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRateHz = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                }
                if (retrieverBitrateBps <= 0 && format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                    retrieverBitrateBps = format.getInteger(MediaFormat.KEY_BIT_RATE)
                }
                break
            }
        }
    } catch (_: Exception) {
    } finally {
        try { extractor.release() } catch (_: Exception) {}
    }

    if (channelCount <= 0) channelCount = 2
    if (sampleRateHz <= 0) sampleRateHz = 44100

    val fileTypeStr = when {
        ext == "FLAC" || mimeType.contains("flac", ignoreCase = true) -> "FLAC"
        ext == "MP3" || mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
        ext == "AAC" || ext == "M4A" || mimeType.contains("aac", ignoreCase = true) -> "AAC"
        ext == "WAV" || mimeType.contains("wav", ignoreCase = true) -> "WAV"
        ext == "OGG" || mimeType.contains("ogg", ignoreCase = true) -> "OGG"
        ext == "OPUS" || mimeType.contains("opus", ignoreCase = true) -> "OPUS"
        ext.isNotBlank() -> ext
        else -> "AUDIO"
    }

    // Calculate bitrate from file size and duration to fix VBR Xing header (32kbps) bug
    var calculatedKbps = 0
    val fileObj = if (song.path.isNotBlank()) File(song.path) else null
    val fileSize = if (fileObj != null && fileObj.exists()) fileObj.length() else song.size

    if (fileSize > 0 && song.duration > 0) {
        val durationSec = song.duration / 1000.0
        val sizeBits = fileSize * 8.0
        val bps = sizeBits / durationSec
        calculatedKbps = (bps / 1000.0).toInt()
    }

    val retrieverKbps = if (retrieverBitrateBps > 1000) {
        (retrieverBitrateBps / 1000.0).toInt()
    } else {
        retrieverBitrateBps
    }

    val finalKbps: Int = when {
        calculatedKbps in 32..4000 -> {
            if (retrieverKbps in 1..48 && calculatedKbps >= 96) {
                // Correct 32kbps VBR header artifact
                snapToStandardBitrate(calculatedKbps)
            } else if (retrieverKbps in 64..4000) {
                snapToStandardBitrate(retrieverKbps)
            } else {
                snapToStandardBitrate(calculatedKbps)
            }
        }
        retrieverKbps > 0 -> snapToStandardBitrate(retrieverKbps)
        else -> 320
    }

    val bitrateStr = when {
        fileTypeStr == "FLAC" || fileTypeStr == "WAV" -> {
            if (finalKbps > 0) "$finalKbps kbps (Lossless)" else "Lossless"
        }
        else -> "$finalKbps kbps"
    }

    val sampleRateStr = String.format(Locale.US, "%.1f kHz", sampleRateHz / 1000.0)

    val channelsStr = when (channelCount) {
        1 -> "Mono (1 ch)"
        2 -> "Stereo (2 ch)"
        6 -> "5.1 Surround (6 ch)"
        8 -> "7.1 Surround (8 ch)"
        else -> "$channelCount Channels"
    }

    return AudioTechDetails(
        fileType = fileTypeStr,
        bitrate = bitrateStr,
        sampleRate = sampleRateStr,
        channels = channelsStr
    )
}

private fun snapToStandardBitrate(kbps: Int): Int {
    val standardBitrates = intArrayOf(320, 256, 224, 192, 160, 128, 112, 96, 64)
    for (std in standardBitrates) {
        if (abs(kbps - std) <= 12) {
            return std
        }
    }
    return kbps
}
