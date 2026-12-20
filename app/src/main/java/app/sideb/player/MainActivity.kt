package app.sideb.player

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sideb.player.data.createSideBImageLoader
import app.sideb.player.player.PlayerViewModel
import app.sideb.player.ui.library.LibraryScreen
import app.sideb.player.ui.library.LibraryViewModel
import app.sideb.player.ui.nowplaying.NowPlayingScreen
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTheme
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            SideBTheme {
                SideBApp()
            }
        }
    }
}

@Composable
private fun SideBApp(
    libraryViewModel: LibraryViewModel = viewModel(),
    playerViewModel: PlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val imageLoader = remember(context) { createSideBImageLoader(context) }
    val errorSnackbarHostState = remember { SnackbarHostState() }

    var hasRequestedPermissionOnce by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }

    val permissionsToRequest = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasRequestedPermissionOnce = true
        libraryViewModel.onPermissionStatusChanged(hasAudioPermission(context))
    }

    LaunchedEffect(Unit) {
        libraryViewModel.onPermissionStatusChanged(hasAudioPermission(context))
    }

    LaunchedEffect(playbackState.hasActiveTrack) {
        if (!playbackState.hasActiveTrack) {
            showNowPlaying = false
        }
    }

    LaunchedEffect(playerViewModel) {
        playerViewModel.errorEvents.collectLatest { message ->
            errorSnackbarHostState.currentSnackbarData?.dismiss()
            errorSnackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                libraryViewModel.onPermissionStatusChanged(hasAudioPermission(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!uiState.hasAudioPermission) {
        PermissionOnboardingScreen(
            showSettingsShortcut = hasRequestedPermissionOnce,
            onRequestPermission = { permissionLauncher.launch(permissionsToRequest) },
            onOpenSettings = { openAppSettings(context) }
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            LibraryScreen(
                uiState = uiState,
                playbackState = playbackState,
                imageLoader = imageLoader,
                onRescan = libraryViewModel::rescanLibrary,
                onSelectTab = libraryViewModel::selectTab,
                onOpenFolder = libraryViewModel::openFolder,
                onCloseFolder = libraryViewModel::closeFolder,
                onSetSearchActive = libraryViewModel::setSearchActive,
                onSearchQueryChange = libraryViewModel::onSearchQueryChange,
                onSetSortOption = libraryViewModel::setSortOption,
                onApplyFolders = libraryViewModel::saveAllowedFolders,
                onResetFolders = libraryViewModel::resetFolderWhitelist,
                onToggleFavorite = libraryViewModel::toggleFavorite,
                onPlayTracks = playerViewModel::playTracks,
                onPlayShuffled = playerViewModel::playShuffled,
                onTogglePlayPause = playerViewModel::togglePlayPause,
                onSkipPrevious = playerViewModel::skipToPrevious,
                onSkipNext = playerViewModel::skipToNext,
                onOpenNowPlaying = { showNowPlaying = true }
            )

            AnimatedVisibility(
                visible = showNowPlaying && playbackState.hasActiveTrack,
                enter = slideInVertically(
                    animationSpec = tween(durationMillis = 280),
                    initialOffsetY = { it }
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = slideOutVertically(
                    animationSpec = tween(durationMillis = 240),
                    targetOffsetY = { it }
                ) + fadeOut(animationSpec = tween(durationMillis = 180))
            ) {
                val currentTrackId = playbackState.currentTrackId
                NowPlayingScreen(
                    playbackState = playbackState,
                    isFavorite = currentTrackId != null && currentTrackId in uiState.favoriteTrackIds,
                    imageLoader = imageLoader,
                    onToggleFavorite = {
                        currentTrackId?.let(libraryViewModel::toggleFavorite)
                    },
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                    onSkipPrevious = playerViewModel::skipToPrevious,
                    onSkipNext = playerViewModel::skipToNext,
                    onSeekTo = playerViewModel::seekTo,
                    onToggleShuffle = playerViewModel::toggleShuffle,
                    onCycleRepeat = playerViewModel::cycleRepeatMode,
                    onRefreshQueue = playerViewModel::refreshQueue,
                    onPlayQueueIndex = playerViewModel::playQueueIndex,
                    onMoveQueueItem = playerViewModel::moveQueueItem,
                    onRemoveQueueItem = playerViewModel::removeFromQueue,
                    onRestoreQueueItem = playerViewModel::restoreToQueue,
                    onDismiss = { showNowPlaying = false }
                )
            }

            SnackbarHost(
                hostState = errorSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SideBColors.SurfaceElevated,
                    contentColor = SideBColors.TextPrimary,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionOnboardingScreen(
    showSettingsShortcut: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = SideBColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SideBColors.AccentDim)
                        .border(
                            1.dp,
                            SideBColors.Accent.copy(alpha = 0.45f),
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column {
                    Text(
                        text = "Side B",
                        style = MaterialTheme.typography.headlineSmall,
                        color = SideBColors.TextPrimary
                    )
                    Text(
                        text = "Личная офлайн-фонотека",
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextSecondary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(SideBColors.SurfaceCard)
                        .border(1.dp, SideBColors.Outline, RoundedCornerShape(24.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SideBColors.AccentDim),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = SideBColors.Accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Доступ к аудиофайлам",
                        style = MaterialTheme.typography.headlineSmall,
                        color = SideBColors.TextPrimary
                    )

                    Text(
                        text = "Разреши чтение музыки на устройстве, чтобы Side B нашёл твои треки. После этого ты сможешь оставить только нужные папки вроде Music и Download.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary
                    )
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onRequestPermission()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SideBColors.Accent,
                        contentColor = SideBColors.OnAccent
                    )
                ) {
                    Text(
                        text = "Разрешить доступ к музыке",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (showSettingsShortcut) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, SideBColors.Outline)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = SideBColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Открыть настройки приложения",
                            color = SideBColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

private fun hasAudioPermission(context: Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    )
    context.startActivity(intent)
}
