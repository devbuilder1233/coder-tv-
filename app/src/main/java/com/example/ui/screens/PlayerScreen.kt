package com.example.ui.screens

import android.app.Activity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.AspectMode
import com.example.data.model.ChannelEntity
import com.example.ui.PlayerState
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.LiveBadge
import com.example.ui.components.QualityBadge
import com.example.ui.components.TvFocusableCard
import com.example.ui.components.formatRemaining
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiveRed
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playerState: PlayerState,
    zapChannels: List<ChannelEntity>,
    aspectMode: AspectMode,
    nowMs: Long,
    onClose: () -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit,
    onNextChannel: () -> Unit,
    onPrevChannel: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSwitchAlternateStream: () -> Boolean,
    onCycleAspectMode: (AspectMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val channel = playerState.activeChannel ?: return
    val streamUrl = playerState.activeStreamUrl ?: return
    val context = LocalContext.current

    var isBuffering by remember(streamUrl) { mutableStateOf(true) }
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var retryCounter by remember { mutableIntStateOf(0) }
    var autoFailoverAttempted by remember(channel.id) { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var showDrawer by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var detectedResolution by remember(streamUrl) { mutableStateOf<String?>(null) }
    val rootFocusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val exoPlayer = remember(context) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                10_000, // min buffer
                30_000, // max buffer
                1_500,  // fast start for channel zapping
                2_500   // rebuffer resume
            )
            .build()
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    // Pause audio on background / resume cleanly on return (prevents blasting audio after pressing Home)
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                Lifecycle.Event.ON_START -> if (playbackError == null) exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep screen awake during live TV playback & cleanly release ExoPlayer
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            exoPlayer.release()
        }
    }

    // Prepare HLS / progressive media source honoring per-stream headers
    LaunchedEffect(streamUrl, retryCounter) {
        isBuffering = true
        playbackError = null
        val activeStream = playerState.activeStream
        val headers = buildMap {
            if (!activeStream?.referrer.isNullOrBlank()) {
                put("Referer", activeStream!!.referrer!!)
            } else if (!channel.streamReferrer.isNullOrBlank()) {
                put("Referer", channel.streamReferrer)
            }
        }
        val userAgent = activeStream?.userAgent?.takeIf { it.isNotBlank() }
            ?: channel.streamUserAgent?.takeIf { it.isNotBlank() }
            ?: "WorldCastTV/1.0 (Android TV)"

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(18_000)
            .setAllowCrossProtocolRedirects(true)
            .apply {
                if (headers.isNotEmpty()) setDefaultRequestProperties(headers)
            }

        val mediaItem = MediaItem.fromUri(streamUrl)
        val mediaSource = if (streamUrl.contains(".m3u8", ignoreCase = true)) {
            HlsMediaSource.Factory(httpFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
        } else {
            DefaultMediaSourceFactory(httpFactory)
                .createMediaSource(mediaItem)
        }

        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Mute sync
    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    // Observe player state and handle automatic failover once if alternate streams exist
    DisposableEffect(exoPlayer, channel.id, playerState.streams.size) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        isBuffering = true
                    }
                    Player.STATE_READY -> {
                        isBuffering = false
                        playbackError = null
                    }
                    Player.STATE_ENDED -> {
                        isBuffering = false
                    }
                    Player.STATE_IDLE -> Unit
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) {
                    detectedResolution = when {
                        videoSize.height >= 2000 -> "4K"
                        videoSize.height >= 1000 -> "1080p"
                        videoSize.height >= 700 -> "720p"
                        videoSize.height >= 460 -> "480p"
                        else -> "${videoSize.height}p"
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                if (!autoFailoverAttempted && playerState.streams.size > 1) {
                    autoFailoverAttempted = true
                    if (onSwitchAlternateStream()) {
                        return
                    }
                }
                playbackError = error.localizedMessage ?: "Live stream is unavailable right now."
                showControls = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Watchdog: prevent infinite spinner on unresponsive public streams on real devices
    LaunchedEffect(streamUrl, isBuffering, retryCounter) {
        if (isBuffering && playbackError == null) {
            delay(18_000L)
            if (isBuffering && playbackError == null) {
                if (!autoFailoverAttempted && playerState.streams.size > 1) {
                    autoFailoverAttempted = true
                    if (onSwitchAlternateStream()) return@LaunchedEffect
                }
                isBuffering = false
                playbackError = "Stream timed out. This channel may be offline or geo-restricted."
                showControls = true
            }
        }
    }

    // Auto-hide OSD overlay after 5 seconds when playing smoothly
    LaunchedEffect(showControls, showDrawer, interactionTick, playbackError, isBuffering) {
        if (showControls && !showDrawer && playbackError == null && !isBuffering) {
            delay(5_000L)
            showControls = false
        }
    }

    LaunchedEffect(Unit) {
        runCatching { rootFocusRequester.requestFocus() }
    }

    BackHandler {
        when {
            showDrawer -> showDrawer = false
            else -> onClose()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    interactionTick++
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_DPAD_UP -> {
                            if (!showDrawer) {
                                onNextChannel()
                                showControls = true
                                return@onPreviewKeyEvent true
                            }
                        }
                        KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!showDrawer) {
                                onPrevChannel()
                                showControls = true
                                return@onPreviewKeyEvent true
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (!showDrawer) {
                                showDrawer = true
                                showControls = true
                                return@onPreviewKeyEvent true
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (showDrawer) {
                                showDrawer = false
                                return@onPreviewKeyEvent true
                            } else {
                                showControls = !showControls
                                return@onPreviewKeyEvent true
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                            if (!showDrawer && !showControls) {
                                showControls = true
                                return@onPreviewKeyEvent true
                            }
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            showControls = true
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY -> {
                            exoPlayer.play()
                            showControls = true
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            exoPlayer.pause()
                            showControls = true
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                false
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (showDrawer) {
                    showDrawer = false
                } else {
                    showControls = !showControls
                    interactionTick++
                }
            }
    ) {
        // Real Media3 Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    resizeMode = aspectMode.toResizeMode()
                }
            },
            update = { view ->
                if (view.player != exoPlayer) view.player = exoPlayer
                view.resizeMode = aspectMode.toResizeMode()
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("media3_player_surface")
        )

        // Buffering State with Broadcast Backdrop
        AnimatedVisibility(
            visible = isBuffering && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = SignalCyan,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "Tuning to ${channel.name}…",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    if (playerState.streams.size > 1) {
                        Text(
                            text = "Source ${playerState.activeStreamIndex + 1} of ${playerState.streams.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Clean Broadcast Error State
        AnimatedVisibility(
            visible = playbackError != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_tv_hero_backdrop),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBg.copy(alpha = 0.85f))
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .padding(24.dp)
                        .testTag("player_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = LiveRed,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = stringResource(R.string.player_error_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.player_error_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { retryCounter++ },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SignalCyan,
                                    contentColor = ObsidianBg
                                ),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.retry), style = MaterialTheme.typography.labelLarge)
                            }
                            if (playerState.streams.size > 1) {
                                OutlinedButton(
                                    onClick = { onSwitchAlternateStream() },
                                    border = BorderStroke(1.dp, SignalCyan),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Alt Source", color = SignalCyan, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            OutlinedButton(
                                onClick = onNextChannel,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Next CH", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Auto-hiding Broadcast OSD Overlay
        AnimatedVisibility(
            visible = showControls && !showDrawer,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                // Top Gradient Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.9f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        LiveBadge()
                        Spacer(modifier = Modifier.width(10.dp))
                        QualityBadge(quality = detectedResolution ?: playerState.activeStream?.quality ?: channel.streamQuality)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = formatTimeShort(nowMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onToggleFavorite(channel.id) },
                            modifier = Modifier.testTag("player_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (playerState.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = stringResource(R.string.cd_favorite_toggle, channel.name),
                                tint = if (playerState.isFavorite) BroadcastAmber else TextPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                val next = AspectMode.entries[(aspectMode.ordinal + 1) % AspectMode.entries.size]
                                onCycleAspectMode(next)
                            },
                            modifier = Modifier.testTag("player_aspect_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AspectRatio,
                                contentDescription = stringResource(R.string.cd_aspect_toggle),
                                tint = SignalCyan
                            )
                        }
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier.testTag("player_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = stringResource(R.string.cd_mute_toggle),
                                tint = TextPrimary
                            )
                        }
                        IconButton(
                            onClick = { showDrawer = true },
                            modifier = Modifier.testTag("player_drawer_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.List,
                                contentDescription = stringResource(R.string.cd_drawer_toggle),
                                tint = SignalCyan
                            )
                        }
                    }
                }

                // Bottom Broadcast Info Banner + Zapping Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.94f))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChannelLogoBox(
                                logoUrl = channel.logoUrl,
                                channelName = channel.name,
                                modifier = Modifier.size(62.dp),
                                cornerRadius = 12.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CH ${channel.number} · ${channel.flagEmoji} ${channel.countryName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCyan,
                                    maxLines = 1
                                )
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val curr = playerState.currentProgram
                                val next = playerState.nextProgram
                                Text(
                                    text = curr?.title ?: "Live Broadcast · ${channel.primaryCategory.replaceFirstChar { it.uppercaseChar() }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (curr != null && curr.endTimeMs > curr.startTimeMs) {
                                    val prog = ((nowMs - curr.startTimeMs).toFloat() / (curr.endTimeMs - curr.startTimeMs)).coerceIn(0f, 1f)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(0.75f)
                                    ) {
                                        LinearProgressIndicator(
                                            progress = { prog },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(2.dp)),
                                            color = SignalCyan,
                                            trackColor = HairlineBorder
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = formatRemaining(curr.endTimeMs, nowMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                    if (next != null) {
                                        Text(
                                            text = "Up next: ${next.title} (${formatTimeShort(next.startTimeMs)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Quick Channel Zap Controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (playerState.streams.size > 1) {
                                IconButton(
                                    onClick = { onSwitchAlternateStream() },
                                    modifier = Modifier.testTag("player_alt_stream_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = stringResource(R.string.player_switch_stream),
                                        tint = BroadcastAmber
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ElevatedSurface.copy(alpha = 0.9f),
                                border = BorderStroke(1.dp, HairlineBorder)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = onPrevChannel,
                                        modifier = Modifier.testTag("player_prev_channel_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = stringResource(R.string.player_channel_down),
                                            tint = TextPrimary
                                        )
                                    }
                                    Text(
                                        text = "CH",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalCyan
                                    )
                                    IconButton(
                                        onClick = onNextChannel,
                                        modifier = Modifier.testTag("player_next_channel_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowUp,
                                            contentDescription = stringResource(R.string.player_channel_up),
                                            tint = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "D-Pad ▲/▼ Zap · ◀ Mini-Guide · OK Controls · Aspect: ${aspectMode.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        // Slide-in Quick Mini-Guide Drawer
        AnimatedVisibility(
            visible = showDrawer,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(320.dp)
                    .background(MidnightSurface.copy(alpha = 0.96f))
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp)
                    .testTag("player_mini_guide_drawer")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Quick Channels",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        IconButton(onClick = { showDrawer = false }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Close mini-guide",
                                tint = SignalCyan
                            )
                        }
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(zapChannels.take(250), key = { it.id }) { ch ->
                            val isActive = ch.id == channel.id
                            TvFocusableCard(
                                onClick = {
                                    onSelectChannel(ch)
                                    showDrawer = false
                                    showControls = true
                                },
                                isSelected = isActive,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(62.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ch.number.toString().padStart(2, '0'),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isActive) SignalCyan else TextMuted,
                                        modifier = Modifier.width(26.dp)
                                    )
                                    ChannelLogoBox(
                                        logoUrl = ch.logoUrl,
                                        channelName = ch.name,
                                        modifier = Modifier.size(38.dp),
                                        cornerRadius = 8.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isActive) SignalCyan else TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${ch.flagEmoji} ${ch.countryName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun AspectMode.toResizeMode(): Int = when (this) {
    AspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    AspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    AspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
}
