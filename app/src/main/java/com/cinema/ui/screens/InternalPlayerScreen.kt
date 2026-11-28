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
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * [streamUrl] is a direct media URL sniffed out of a provider's embed page.
 * Almost every one of these CDNs hotlink-checks the Referer (and sometimes
 * the User-Agent) on every request — segment requests included — and 403s
 * anything that doesn't carry the same values the embed page itself used.
 * That's why playback silently failed before: ExoPlayer was fetching the
 * stream with no headers at all, so it only ever "worked" through the
 * in-page WebView player, which naturally sends them. Passing the captured
 * headers into the HTTP data source is what lets this screen play the
 * stream on its own, with no WebView/site in the loop.
 */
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

    // Lock screen to landscape while playing
    DisposableEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val exoPlayer = remember {
        val requestHeaders = buildMap {
            if (!referer.isNullOrBlank()) put("Referer", referer)
        }

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .apply {
                if (!userAgent.isNullOrBlank()) setUserAgent(userAgent)
                if (requestHeaders.isNotEmpty()) setDefaultRequestProperties(requestHeaders)
            }

        val mediaSourceFactory = DefaultMediaSourceFactory(httpDataSourceFactory)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                setMediaItem(MediaItem.fromUri(streamUrl))
                playWhenReady = true
                prepare()
            }
    }

    DisposableEffect(Unit) { onDispose { exoPlayer.release() } }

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

        // Back + title overlay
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
