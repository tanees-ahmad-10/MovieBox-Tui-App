package com.moviebox.android

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import com.moviebox.android.data.*
import com.moviebox.android.player.PlayerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Background = Color(0xFF090B12)
private val Surface = Color(0xFF141827)
private val SurfaceRaised = Color(0xFF1B2133)
private val Violet = Color(0xFF8B5CF6)
private val Cyan = Color(0xFF52D6C8)
private val Muted = Color(0xFF9AA3B8)

private enum class FlowStep(val title: String, val subtitle: String) {
    AUDIO("Audio", "Choose language"), QUALITY("Quality", "Choose a release"), SUBTITLES("Subtitles", "Choose captions")
}

class MainActivity : ComponentActivity() {
    private val api = MovieBoxApi()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MovieBoxShell(api) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieBoxApp(api: MovieBoxApi) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Discover movies, series and anime") }
    var results by remember { mutableStateOf(emptyList<MovieItem>()) }
    var selected by remember { mutableStateOf<MovieItem?>(null) }
    var source by remember { mutableStateOf<SourceRef?>(null) }
    var details by remember { mutableStateOf<MediaDetails?>(null) }
    var releases by remember { mutableStateOf(emptyList<Release>()) }
    var season by remember { mutableIntStateOf(0) }
    var episode by remember { mutableIntStateOf(0) }
    var step by remember { mutableStateOf(FlowStep.AUDIO) }
    var selectedAudio by remember { mutableStateOf<AudioOption?>(null) }
    var selectedRelease by remember { mutableStateOf<Release?>(null) }
    var subtitleUri by remember { mutableStateOf<Uri?>(null) }
    var subtitleLabel by remember { mutableStateOf("No subtitle selected") }
    var showPlayerChoices by remember { mutableStateOf(false) }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            subtitleUri = uri
            subtitleLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "External subtitle"
        }
    }

    fun launchWork(block: suspend () -> Unit) {
        lifecycleScopeLaunch(context) {
            busy = true
            message = "Please wait…"
            try { block() } catch (e: Exception) { message = e.message ?: "Something went wrong" } finally { busy = false }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Violet, secondary = Cyan, background = Background, surface = Surface)) {
        Scaffold(
            containerColor = Background,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Brush.linearGradient(listOf(Violet, Color(0xFF5141B8)))), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Movie, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("moviebox", fontWeight = FontWeight.Black, color = Color.White)
                            Text(" MOBILE", color = Cyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    },
                    navigationIcon = {
                        if (selected != null) IconButton(onClick = {
                            when {
                                step == FlowStep.AUDIO -> { selected = null; details = null; releases = emptyList() }
                                step == FlowStep.QUALITY -> step = FlowStep.AUDIO
                                step == FlowStep.SUBTITLES -> step = FlowStep.QUALITY
                            }
                        }) { Icon(Icons.Default.ArrowBack, "Back", tint = Color.White) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
                )
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (selected == null) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                        Spacer(Modifier.height(12.dp))
                        Text("YOUR NEXT WATCH", color = Cyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text("Find your\nnext favourite.", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, lineHeight = MaterialTheme.typography.headlineLarge.lineHeight)
                        Text("Movies, series and anime — all in one place.", color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
                        OutlinedTextField(
                            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Search titles…", color = Muted) }, singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, null, tint = Violet) },
                            trailingIcon = { TextButton(enabled = query.isNotBlank() && !busy, onClick = {
                                launchWork { results = withContext(Dispatchers.IO) { api.search(query.trim()) }; message = "${results.size} titles found" }
                            }) { Text("SEARCH", fontWeight = FontWeight.Bold) } },
                            shape = RoundedCornerShape(18.dp), colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Violet, unfocusedBorderColor = SurfaceRaised,
                                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                cursorColor = Cyan, focusedContainerColor = Surface, unfocusedContainerColor = Surface
                            )
                        )
                        if (message.isNotBlank()) Text(message, color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Violet, trackColor = SurfaceRaised)
                    }
                    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(results) { item ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).clickable {
                                    selected = item
                                    source = item.sources.firstOrNull()
                                    launchWork {
                                        val src = source ?: error("No source available")
                                        details = withContext(Dispatchers.IO) { api.details(src) }
                                        val dubs = details?.dubs.orEmpty()
                                        selectedAudio = dubs.firstOrNull() ?: AudioOption(src.value, "Original", "Original audio")
                                        val firstSeason = details?.seasons?.firstOrNull()
                                        season = firstSeason?.number ?: 0
                                        episode = firstSeason?.episodes?.firstOrNull()?.number ?: 0
                                        releases = withContext(Dispatchers.IO) { api.releases(SourceRef(src.provider, selectedAudio!!.subjectId), season, episode) }
                                        step = FlowStep.AUDIO
                                    }
                                }.padding(10.dp), verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(item.posterUrl, null, Modifier.size(82.dp, 116.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                    Text(item.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("${item.year ?: "Year unknown"}  •  ${item.mediaType}", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp))
                                    Text("${item.sources.size} source${if (item.sources.size == 1) "" else "s"} available", color = Cyan, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 9.dp))
                                }
                                Text("›", color = Violet, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 8.dp))
                            }
                        }
                    }
                } else {
                    val media = details
                    if (media == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Violet) }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            FlowHeader(step)
                            Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(media.posterUrl, null, Modifier.size(64.dp, 88.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(media.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("${media.year ?: ""}  •  ${media.mediaType}", color = Muted, style = MaterialTheme.typography.bodySmall)
                                    if (media.seasons.isNotEmpty()) Text("Season ${season}  •  Episode ${episode}", color = Cyan, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                            HorizontalDivider(color = SurfaceRaised)
                            when (step) {
                                FlowStep.AUDIO -> {
                                    SectionIntro("Choose audio", "Select the language version you want to watch.")
                                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        val options = media.dubs.ifEmpty { listOf(AudioOption(source?.value.orEmpty(), "Original", "Original audio")) }
                                        items(options) { audio ->
                                            ChoiceCard(title = audio.label.ifBlank { audio.language }, subtitle = audio.language, selected = selectedAudio?.subjectId == audio.subjectId, tag = "AUDIO") {
                                                selectedAudio = audio
                                            }
                                        }
                                    }
                                    BottomAction("Continue to quality", enabled = selectedAudio != null && !busy) {
                                        val src = source ?: return@BottomAction
                                        val audio = selectedAudio ?: return@BottomAction
                                        launchWork { releases = withContext(Dispatchers.IO) { api.releases(SourceRef(src.provider, audio.subjectId), season, episode) }; step = FlowStep.QUALITY }
                                    }
                                }
                                FlowStep.QUALITY -> {
                                    SectionIntro("Choose quality", "Pick a release preset. Options depend on the source.")
                                    if (media.seasons.isNotEmpty()) {
                                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            media.seasons.forEach { s -> FilterChip(selected = season == s.number, onClick = {
                                                season = s.number; episode = s.episodes.firstOrNull()?.number ?: 0
                                                val src = source; val audio = selectedAudio
                                                if (src != null && audio != null) launchWork { releases = withContext(Dispatchers.IO) { api.releases(SourceRef(src.provider, audio.subjectId), season, episode) } }
                                            }, label = { Text("S${s.number}") }) }
                                        }
                                        val eps = media.seasons.firstOrNull { it.number == season }?.episodes.orEmpty()
                                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            eps.take(8).forEach { ep -> FilterChip(selected = episode == ep.number, onClick = {
                                                episode = ep.number
                                                val src = source; val audio = selectedAudio
                                                if (src != null && audio != null) launchWork { releases = withContext(Dispatchers.IO) { api.releases(SourceRef(src.provider, audio.subjectId), season, episode) } }
                                            }, label = { Text("E${ep.number}") }) }
                                        }
                                    }
                                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 18.dp), color = Violet)
                                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(releases) { release ->
                                            ChoiceCard(
                                                title = release.quality ?: "Auto quality",
                                                subtitle = "${release.codec ?: "Codec unknown"}  •  ${release.language ?: selectedAudio?.language ?: "Audio"}  •  ${formatSize(release.sizeBytes)}",
                                                selected = selectedRelease?.index == release.index,
                                                tag = release.sources.firstOrNull()?.uppercase() ?: "SOURCE"
                                            ) { selectedRelease = release }
                                        }
                                        if (releases.isEmpty() && !busy) item { EmptyMessage("No releases returned", "Try another audio language or episode.") }
                                    }
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(enabled = selectedRelease != null, onClick = {
                                            val src = source; val rel = selectedRelease
                                            if (src != null && rel != null) { download(context, api.streamUrl(SourceRef(src.provider, selectedAudio?.subjectId ?: src.value), rel, season, episode), rel); message = "Download started in the background." }
                                        }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Icon(Icons.Default.Download, null); Spacer(Modifier.width(6.dp)); Text("Download") }
                                        Button(enabled = selectedRelease != null, onClick = { step = FlowStep.SUBTITLES }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Continue"); Spacer(Modifier.width(5.dp)); Text("→") }
                                    }
                                }
                                FlowStep.SUBTITLES -> {
                                    SectionIntro("Subtitles", "Choose captions before starting playback.")
                                    Column(Modifier.weight(1f).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ChoiceCard("No subtitles", "Play without captions", selected = subtitleUri == null && subtitleLabel == "No subtitle selected", tag = "OFF") { subtitleUri = null; subtitleLabel = "No subtitle selected" }
                                        ChoiceCard("Load subtitle file", subtitleLabel.takeIf { it != "No subtitle selected" } ?: "Choose an .srt, .vtt or .ass file from your device", selected = subtitleUri != null, tag = "LOCAL") {
                                            subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream"))
                                        }
                                        Surface(color = Surface, shape = RoundedCornerShape(14.dp)) {
                                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                                                Icon(Icons.Default.Subtitles, null, tint = Cyan)
                                                Spacer(Modifier.width(10.dp))
                                                Text("Embedded captions will appear in the player when the selected stream provides subtitle tracks. Online subtitle discovery is the next engine integration; this screen currently supports local subtitle files.", color = Muted, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    BottomAction("Choose player", enabled = selectedRelease != null) { showPlayerChoices = true }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPlayerChoices && selectedRelease != null && source != null) {
        AlertDialog(
            onDismissRequest = { showPlayerChoices = false },
            containerColor = Surface,
            title = { Text("Where do you want to watch?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Start inside MovieBox or hand the stream to VLC or another compatible player.", color = Muted) },
            confirmButton = { TextButton(onClick = {
                val src = source!!; val audio = selectedAudio
                val url = api.streamUrl(SourceRef(src.provider, audio?.subjectId ?: src.value), selectedRelease!!, season, episode)
                context.startActivity(Intent(context, PlayerActivity::class.java).putExtra("url", url).putExtra("title", details?.title ?: "MovieBox").putExtra("subtitleUri", subtitleUri?.toString()))
                showPlayerChoices = false
            }) { Text("MovieBox player") } },
            dismissButton = { TextButton(onClick = {
                val src = source!!; val audio = selectedAudio
                val url = api.streamUrl(SourceRef(src.provider, audio?.subjectId ?: src.value), selectedRelease!!, season, episode)
                val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), "video/*")
                context.startActivity(Intent.createChooser(intent, "Open with")); showPlayerChoices = false
            }) { Text("Open in VLC / other app") } }
        )
    }
}

@Composable
private fun FlowHeader(step: FlowStep) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            FlowStep.entries.forEachIndexed { index, item ->
                val active = item == step
                val done = FlowStep.entries.indexOf(step) > index
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(if (active || done) Violet else SurfaceRaised), contentAlignment = Alignment.Center) {
                        Text(if (done) "✓" else "${index + 1}", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    }
                    Text(item.title, color = if (active) Color.White else Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(SurfaceRaised))
        Box(Modifier.fillMaxWidth((FlowStep.entries.indexOf(step) + 1) / 3f).height(3.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Violet, Cyan))))
    }
}

@Composable
private fun SectionIntro(title: String, subtitle: String) {
    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ChoiceCard(title: String, subtitle: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (selected) Color(0xFF292344) else Surface)
            .clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) Violet.copy(alpha = .24f) else SurfaceRaised), contentAlignment = Alignment.Center) {
            Icon(if (tag == "LOCAL" || tag == "OFF") Icons.Default.Subtitles else Icons.Default.Tune, null, tint = if (selected) Cyan else Violet)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(if (selected) "✓" else "", color = Cyan, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BottomAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp).height(52.dp), shape = RoundedCornerShape(15.dp)) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyMessage(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatSize(bytes: Long?): String = when {
    bytes == null || bytes <= 0 -> "Size unknown"
    bytes >= 1024L * 1024 * 1024 -> "%.2f GB".format(bytes.toDouble() / (1024.0 * 1024 * 1024))
    else -> "${bytes / (1024L * 1024)} MB"
}

private fun download(context: Context, url: String, release: Release) {
    val filename = release.filename.ifBlank { "MovieBox-${System.currentTimeMillis()}.mp4" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val request = DownloadManager.Request(Uri.parse(url)).setTitle(filename)
        .setDescription("MovieBox · ${release.quality ?: "Auto quality"}")
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "MovieBox/$filename")
        .setAllowedOverMetered(true).setAllowedOverRoaming(false)
    (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
}

private fun lifecycleScopeLaunch(context: Context, block: suspend () -> Unit) {
    (context as? ComponentActivity)?.lifecycleScope?.launch { block() }
}
