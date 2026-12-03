package com.alin4k.iptv

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(item: MediaItem, onClose: () -> Unit) {
    val context = LocalContext.current
    val retryScope = rememberCoroutineScope()

    BackHandler { onClose() }
    var playerError by remember(item.streamUrl) { mutableStateOf<String?>(null) }
    var isBuffering by remember(item.streamUrl) { mutableStateOf(true) }
    var retryCount by remember(item.streamUrl) { mutableIntStateOf(0) }

    val exoPlayer = remember(item.id, item.streamUrl, item.httpHeaders) {
        val requestHeaders = linkedMapOf(
            "User-Agent" to "Mozilla/5.0 (Linux; Android TV) AppleWebKit/537.36 Chrome/120.0 Safari/537.36"
        )
        requestHeaders.putAll(item.httpHeaders)
        val httpFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(requestHeaders)
            .setConnectTimeoutMs(30000)
            .setReadTimeoutMs(30000)
            .setAllowCrossProtocolRedirects(true)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val loadControl = DefaultLoadControl.Builder().setBufferDurationsMs(15000, 50000, 1500, 3000).build()
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(4))
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) playerError = null
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "تعذر الاتصال بالخادم. تحقق من الإنترنت أو جرّب لاحقاً."
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "الخادم رفض طلب القناة (HTTP). قد يكون الرابط منتهياً أو يحتاج صلاحية أو Headers."
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> "صيغة البث أو ملف M3U8 غير صالح أو غير مدعوم."
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED -> "ترميز الصوت أو الفيديو غير مدعوم على هذا الجهاز."
                    else -> "${error.errorCodeName}: ${error.message ?: "تعذر تشغيل هذا البث"}"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(item.id, item.streamUrl, item.stalkerToken) {
        playerError = null
        isBuffering = true
        try {
            val sourceUrl = if (item.stalkerChannelId.isNotBlank()) {
                StalkerPortalClient.resolveStream(
                    portalUrl = item.stalkerPortalUrl,
                    macAddress = item.stalkerMacAddress,
                    token = item.stalkerToken,
                    channelId = item.stalkerChannelId
                )
            } else {
                item.streamUrl.trim()
            }
            require(sourceUrl.isNotBlank()) { "رابط البث فارغ" }
            val uri = Uri.parse(sourceUrl)
            val path = (uri.path ?: uri.lastPathSegment.orEmpty()).lowercase()
            val mimeType = when {
                path.endsWith(".m3u8") || path.endsWith(".m3u") -> MimeTypes.APPLICATION_M3U8
                path.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
                path.endsWith(".mp4") || path.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
                path.endsWith(".ts") || path.endsWith(".m2ts") -> MimeTypes.VIDEO_MP2T
                else -> null
            }
            val mediaItem = ExoMediaItem.Builder()
                .setUri(uri)
                .apply { if (mimeType != null) setMimeType(mimeType) }
                .build()
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } catch (error: Exception) {
            isBuffering = false
            playerError = error.message ?: "تعذر تجهيز بث هذه القناة"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    keepScreenOn = true
                }
            },
            update = { it.player = exoPlayer },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && playerError == null) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White
            )
        }

        playerError?.let { message ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.82f)
                    .background(Color(0xDD171717), RoundedCornerShape(14.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("تعذر تشغيل القناة أو الفيلم", color = Color.White, fontWeight = FontWeight.Bold)
                Text(message, color = Color.LightGray, fontSize = 12.sp)
                Button(onClick = {
                    playerError = null
                    isBuffering = true
                    retryCount++
                    retryScope.launch {
                        try {
                            // Stalker links are short-lived: request a fresh portal link on every retry.
                            val retryUrl = if (item.stalkerChannelId.isNotBlank()) {
                                StalkerPortalClient.resolveStream(
                                    portalUrl = item.stalkerPortalUrl,
                                    macAddress = item.stalkerMacAddress,
                                    token = item.stalkerToken,
                                    channelId = item.stalkerChannelId
                                )
                            } else {
                                item.streamUrl.trim()
                            }
                            require(retryUrl.isNotBlank()) { "رابط البث فارغ" }
                            val retryUri = Uri.parse(retryUrl)
                            val retryPath = (retryUri.path ?: retryUri.lastPathSegment.orEmpty()).lowercase()
                            val retryMime = when {
                                retryPath.endsWith(".m3u8") || retryPath.endsWith(".m3u") -> MimeTypes.APPLICATION_M3U8
                                retryPath.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
                                retryPath.endsWith(".mp4") || retryPath.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
                                retryPath.endsWith(".ts") || retryPath.endsWith(".m2ts") -> MimeTypes.VIDEO_MP2T
                                else -> null
                            }
                            val retryItem = ExoMediaItem.Builder().setUri(retryUri)
                                .apply { if (retryMime != null) setMimeType(retryMime) }.build()
                            exoPlayer.setMediaItem(retryItem)
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        } catch (error: Exception) {
                            isBuffering = false
                            playerError = error.message ?: "تعذرت إعادة الاتصال بالقناة"
                        }
                    }
                }) {
                    Text("إعادة المحاولة ($retryCount)")
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Retour", tint = Color.White)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
