package com.shadownet.calculator.feature.evidence.presentation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Protected playback surface for decrypted evidence.
 *
 * All viewers share the same lifecycle: materialize() decrypts the container
 * into an app-private temp file, the viewer renders it, and on dispose (close,
 * navigation, or session lock — which also force-deletes materialized files
 * via the repository) the temp plaintext is released. No decrypted bytes are
 * written to public storage or persistent caches.
 */

private sealed interface PlaybackState {
    data object Loading : PlaybackState
    data class Ready(val file: File) : PlaybackState
    data class Failed(val message: String) : PlaybackState
}

@Composable
private fun rememberMaterialized(
    repository: EvidenceRepository,
    item: EvidenceItem
): PlaybackState {
    var state by remember(item.id) { mutableStateOf<PlaybackState>(PlaybackState.Loading) }
    LaunchedEffect(item.id) {
        state = try {
            PlaybackState.Ready(repository.materialize(item.id))
        } catch (t: Throwable) {
            PlaybackState.Failed("This item could not be decrypted for viewing.")
        }
    }
    DisposableEffect(item.id) {
        onDispose {
            // Best-effort release; repository also purges on session lock.
            (state as? PlaybackState.Ready)?.file?.let { repository.releaseMaterialized(it) }
        }
    }
    return state
}

@Composable
private fun PlaybackScaffold(
    title: String,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .safeDrawingPadding()
            .padding(ShadowSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.semantics { contentDescription = "Close viewer" }
            ) {
                Icon(Icons.Filled.Close, contentDescription = null)
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(ShadowSpacing.sm))
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun LoadingOrError(state: PlaybackState, onClose: () -> Unit) {
    when (state) {
        PlaybackState.Loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(ShadowSpacing.md))
            Text("Decrypting for preview…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        is PlaybackState.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(state.message, color = MaterialTheme.colorScheme.error)
            Spacer(modifier = Modifier.height(ShadowSpacing.md))
            ShadowButton(text = "Close", onClick = onClose)
        }
        is PlaybackState.Ready -> Unit
    }
}

/** Full-screen zoomable/pannable image viewer. */
@Composable
fun EvidenceImageViewer(
    item: EvidenceItem,
    repository: EvidenceRepository,
    onClose: () -> Unit
) {
    val state = rememberMaterialized(repository, item)
    PlaybackScaffold(title = item.title, onClose = onClose) {
        when (state) {
            PlaybackState.Loading, is PlaybackState.Failed -> LoadingOrError(state, onClose)
            is PlaybackState.Ready -> ZoomableImage(file = state.file, description = item.title)
        }
    }
}

@Composable
private fun ZoomableImage(file: File, description: String) {
    val bitmap = remember(file) {
        // Sample down large images to bound memory.
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / sample > 2048 || opts.outHeight / sample > 2048) sample *= 2
        BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        offset = if (scale > 1f) offset + pan else Offset.Zero
    }
    if (bitmap == null) {
        Text("Image could not be decoded.", color = MaterialTheme.colorScheme.error)
    } else {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Evidence image: $description",
            modifier = Modifier
                .fillMaxSize()
                .transformable(transformState)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            contentScale = ContentScale.Fit
        )
    }
}

/** Video/audio playback via Media3 ExoPlayer on the decrypted temp file. */
@Composable
fun EvidenceMediaPlayback(
    item: EvidenceItem,
    repository: EvidenceRepository,
    onClose: () -> Unit
) {
    val state = rememberMaterialized(repository, item)
    PlaybackScaffold(title = item.title, onClose = onClose) {
        when (state) {
            PlaybackState.Loading, is PlaybackState.Failed -> LoadingOrError(state, onClose)
            is PlaybackState.Ready -> ExoPlayback(file = state.file, isAudio = item.type == EvidenceType.AUDIO)
        }
    }
}

@Composable
private fun ExoPlayback(file: File, isAudio: Boolean) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(file.toURI().toString()))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    if (isAudio) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                itemDurationLabel(player),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(ShadowSpacing.md))
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                        contentDescription = "Audio playback controls"
                    }
                },
                modifier = Modifier.fillMaxWidth().height(120.dp)
            )
        }
    } else {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = true
                    contentDescription = "Video playback controls"
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun itemDurationLabel(player: ExoPlayer): String {
    val d = player.duration
    return if (d > 0) formatDurationMs(d) else ""
}

/** In-app PDF preview via android.graphics.pdf.PdfRenderer on decrypted temp. */
@Composable
fun EvidencePdfPreview(
    item: EvidenceItem,
    repository: EvidenceRepository,
    onClose: () -> Unit
) {
    val state = rememberMaterialized(repository, item)
    PlaybackScaffold(title = item.title, onClose = onClose) {
        when (state) {
            PlaybackState.Loading, is PlaybackState.Failed -> LoadingOrError(state, onClose)
            is PlaybackState.Ready -> PdfPages(file = state.file)
        }
    }
}

@Composable
private fun PdfPages(file: File) {
    var pageCount by remember(file) { mutableStateOf(0) }
    var renderer by remember(file) { mutableStateOf<PdfRenderer?>(null) }
    var error by remember(file) { mutableStateOf<String?>(null) }

    LaunchedEffect(file) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(pfd).also { renderer = it; pageCount = it.pageCount }
        }.onFailure {
            error = "This PDF could not be opened for preview."
            pageCount = 0
        }
    }
    DisposableEffect(renderer) {
        onDispose { renderer?.close() }
    }

    when {
        error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
        pageCount == 0 -> CircularProgressIndicator()
        else -> {
            val pagerState = rememberPagerState(pageCount = { pageCount })
            Column {
                Text(
                    "Page ${pagerState.currentPage + 1} of $pageCount",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    PdfPageBitmap(renderer = renderer!!, page = page)
                }
            }
        }
    }
}

@Composable
private fun PdfPageBitmap(renderer: PdfRenderer, page: Int) {
    val bitmap = remember(renderer, page) {
        runCatching {
            renderer.openPage(page).use { p ->
                val bmp = Bitmap.createBitmap(
                    p.width * 2, p.height * 2, Bitmap.Config.ARGB_8888
                )
                bmp.eraseColor(android.graphics.Color.WHITE)
                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }.getOrNull()
    }
    if (bitmap == null) {
        Text("Page could not be rendered.", color = MaterialTheme.colorScheme.error)
    } else {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "PDF page ${page + 1}",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
    }
}

/** Chooses the right protected viewer for an evidence item. */
@Composable
fun EvidencePlaybackHost(
    item: EvidenceItem,
    repository: EvidenceRepository,
    onClose: () -> Unit,
    onExportInstead: () -> Unit
) {
    val isPdf = item.mimeType == "application/pdf" ||
        item.originalFileName?.endsWith(".pdf", ignoreCase = true) == true
    val isImage = item.type == EvidenceType.PHOTO || item.mimeType.startsWith("image/")
    val isMedia = item.type == EvidenceType.VIDEO || item.type == EvidenceType.AUDIO ||
        item.mimeType.startsWith("video/") || item.mimeType.startsWith("audio/")

    when {
        isImage -> EvidenceImageViewer(item, repository, onClose)
        isMedia -> EvidenceMediaPlayback(item, repository, onClose)
        isPdf -> EvidencePdfPreview(item, repository, onClose)
        else -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(ShadowSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "No in-app preview for this file type.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(ShadowSpacing.sm))
            Text(
                "You can export it explicitly — the exported copy will no longer " +
                    "be protected by Shadow Net encryption.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(ShadowSpacing.lg))
            ShadowButton(text = "Export file…", onClick = onExportInstead)
            Spacer(modifier = Modifier.height(ShadowSpacing.sm))
            ShadowButton(text = "Close", onClick = onClose, modifier = Modifier)
        }
    }
}
