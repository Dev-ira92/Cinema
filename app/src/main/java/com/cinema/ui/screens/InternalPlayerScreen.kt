package com.cinema.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
@Composable
fun InternalPlayerScreen(
    streamUrl: String,
    title    : String,
    referer  : String? = null,
    userAgent: String? = null,
    onBack   : () -> Unit
) {
    val context  = LocalContext.current
    val activity = context as? Activity

    // قفل حالت افقی هنگام پخش
    DisposableEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val exoPlayer = remember {
        val requestHeaders = buildMap {
            if (!referer.isNullOrBlank()) {
                put("Referer", referer)
                runCatching {
                    val u = android.net.Uri.parse(referer)
                    if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank())
                        put("Origin", "${u.scheme}://${u.host}")
                }
            }
        }

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .apply {
                if (!userAgent.isNullOrBlank()) setUserAgent(userAgent)
                if (requestHeaders.isNotEmpty()) setDefaultRequestProperties(requestHeaders)
            }

        val mediaSourceFactory = DefaultMediaSourceFactory(httpDataSourceFactory)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                val path = android.net.Uri.parse(streamUrl).path.orEmpty().lowercase()
                val item = MediaItem.Builder().setUri(streamUrl).apply {
                    when {
                        path.endsWith(".m3u8") -> setMimeType(MimeTypes.APPLICATION_M3U8)
                        path.endsWith(".mpd")  -> setMimeType(MimeTypes.APPLICATION_MPD)
                    }
                }.build()
                setMediaItem(item)
                playWhenReady = true
                prepare()
            }
    }

    var playError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playError = "Playback error (${error.errorCodeName}): ${error.cause?.message ?: error.message}"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory  = { ctx ->
                PlayerView(ctx).apply {
                    player        = exoPlayer
                    useController = true
                    resizeMode    = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams  = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        playError?.let { msg ->
            Text(
                text = msg + "\n\nTry 'Re-extract Stream' or the browser player.",
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(16.dp)
            )
        }

        // دکمه بازگشت و عنوان
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick  = { exoPlayer.pause(); onBack() },
                modifier = Modifier.background(
                    Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50)
                )
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text       = title,
                color      = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines   = 1,
                overflow   = TextOverflow.Ellipsis,
                modifier   = Modifier.background(
                    Color.Black.copy(alpha = 0.4f), RoundedCornerShape(6.dp)
                ).padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
