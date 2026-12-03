package com.moviebox.android.player

import android.net.Uri
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.ui.viewinterop.AndroidView

class PlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private val subtitlePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val url = intent.getStringExtra("url") ?: return@registerForActivityResult
            val mime = subtitleMime(uri)
            val subtitle = MediaItem.SubtitleConfiguration.Builder(uri)
                .setMimeType(mime)
                .setLanguage("und")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            player?.setMediaItem(MediaItem.Builder().setUri(Uri.parse(url)).setSubtitleConfigurations(listOf(subtitle)).build())
            player?.prepare(); player?.playWhenReady = true
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra("url") ?: run { finish(); return }
        val title = intent.getStringExtra("title") ?: "Now playing"
        val externalSubtitle = intent.getStringExtra("subtitleUri")?.let(Uri::parse)
        var playbackError by mutableStateOf<String?>(null)
        player = ExoPlayer.Builder(this).build().also {
            it.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playbackError = error.message ?: "The selected stream could not be played."
                }
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) playbackError = null
                }
            })
            val item = MediaItem.Builder().setUri(Uri.parse(url))
            if (externalSubtitle != null) {
                val mime = subtitleMime(externalSubtitle)
                item.setSubtitleConfigurations(listOf(MediaItem.SubtitleConfiguration.Builder(externalSubtitle).setMimeType(mime).setLanguage("und").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()))
            }
            it.setMediaItem(item.build()); it.prepare(); it.playWhenReady = true
        }
        setContent {
            var showTracks by remember { mutableStateOf(false) }
            Column(Modifier.fillMaxSize().background(Color.Black)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { finish() }) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
                    Text(title, color = Color.White, modifier = Modifier.weight(1f))
                    IconButton(onClick = { subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream")) }) { Text("CC", color = Color.White) }
                    IconButton(onClick = { showTracks = true }) { Icon(Icons.Default.Settings, "Audio, video quality and subtitles", tint = Color.White) }
                }
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    AndroidView(factory = { ctx -> PlayerView(ctx).apply { player = this@PlayerActivity.player; useController = true; keepScreenOn = true; resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT } }, modifier = Modifier.fillMaxSize())
                    playbackError?.let { error ->
                        Surface(color = Color(0xEE241D2B), shape = MaterialTheme.shapes.medium, modifier = Modifier.padding(24.dp)) {
                            Column(Modifier.padding(18.dp)) {
                                Text("Playback failed", color = Color.White, style = MaterialTheme.typography.titleMedium)
                                Text(error, color = Color.LightGray, modifier = Modifier.padding(top = 8.dp))
                                Text("Check your connection or try another release.", color = Color.LightGray, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                }
                Text("Audio, video quality and subtitle tracks are available when supplied by the stream.", color = Color.LightGray, modifier = Modifier.padding(16.dp))
            }
            if (showTracks) TrackPicker(onDismiss = { showTracks = false }, onSelect = { type, index ->
                player?.let { p ->
                    val group = p.currentTracks.groups.firstOrNull { it.type == type }
                    if (group != null && index in 0 until group.length) {
                        val override = androidx.media3.common.TrackSelectionOverride(group.mediaTrackGroup, listOf(index))
                        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().clearOverridesOfType(type).addOverride(override).build()
                    }
                }
                showTracks = false
            }, player = player)
        }
    }
    private fun subtitleMime(uri: Uri): String {
        val name = uri.lastPathSegment?.lowercase().orEmpty()
        return when {
            name.endsWith(".srt") || contentResolver.getType(uri) == "application/x-subrip" -> MimeTypes.APPLICATION_SUBRIP
            name.endsWith(".ass") || name.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            name.endsWith(".vtt") || contentResolver.getType(uri) == "text/vtt" -> MimeTypes.TEXT_VTT
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    override fun onStop() { super.onStop(); player?.pause() }
    override fun onDestroy() { player?.release(); player = null; super.onDestroy() }
}

@Composable private fun TrackPicker(onDismiss: () -> Unit, onSelect: (Int, Int) -> Unit, player: ExoPlayer?) {
    val tracks = player?.currentTracks?.groups.orEmpty()
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Playback tracks") }, text = {
        Column {
            listOf("Video quality" to androidx.media3.common.C.TRACK_TYPE_VIDEO, "Audio" to androidx.media3.common.C.TRACK_TYPE_AUDIO, "Subtitles" to androidx.media3.common.C.TRACK_TYPE_TEXT).forEach { (label, type) ->
                Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                val groups = tracks.filter { it.type == type }
                if (groups.isEmpty()) Text("No alternate $label tracks reported", style = MaterialTheme.typography.bodySmall)
                groups.forEach { group -> repeat(group.length) { i ->
                    val format = group.getTrackFormat(i)
                    TextButton(onClick = { onSelect(type, i) }) { Text(format.label ?: format.language ?: "Track ${i + 1}") }
                } }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } })
}
