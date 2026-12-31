package app.sideb.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.sideb.player.R
import app.sideb.player.data.formatFileSize
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTextStyles

@Composable
fun UpdateDialog(
    state: AppUpdateUiState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onInstallNow: () -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = state.availableUpdate ?: return
    val isDownloading = state.stage == AppUpdateDialogStage.DOWNLOADING

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = !isDownloading
        ),
        containerColor = SideBColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(SideBColors.AccentDim),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.stage == AppUpdateDialogStage.READY_TO_INSTALL) {
                            SideBIcons.Check
                        } else {
                            SideBIcons.Download
                        },
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (state.stage) {
                            AppUpdateDialogStage.DOWNLOADING -> stringResource(R.string.update_dialog_downloading_title)
                            AppUpdateDialogStage.READY_TO_INSTALL -> stringResource(R.string.update_dialog_ready_title)
                            AppUpdateDialogStage.NEEDS_INSTALL_PERMISSION -> stringResource(R.string.update_dialog_permission_title)
                            AppUpdateDialogStage.ERROR -> stringResource(R.string.update_dialog_error_title)
                            else -> stringResource(R.string.update_dialog_title, info.versionName)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = SideBColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val versionMeta = buildString {
                        append(
                            stringResource(
                                R.string.update_dialog_versions,
                                state.installedVersionName,
                                info.versionName
                            )
                        )
                        if (info.sizeBytes > 0L) {
                            append(" · ")
                            append(formatFileSize(info.sizeBytes))
                        }
                    }
                    Text(
                        text = versionMeta,
                        style = SideBTextStyles.monoTime,
                        color = SideBColors.TextSecondary
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (state.stage) {
                    AppUpdateDialogStage.AVAILABLE -> {
                        if (info.notes.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SideBColors.SurfaceRecessed)
                                    .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.update_dialog_whats_new).uppercase(),
                                    style = SideBTextStyles.monoBadge,
                                    color = SideBColors.Accent
                                )
                                Text(
                                    text = info.notes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SideBColors.TextPrimary
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.update_dialog_default_notes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SideBColors.TextSecondary
                            )
                        }
                    }

                    AppUpdateDialogStage.DOWNLOADING -> {
                        val progress = state.downloadProgress
                        if (progress >= 0f) {
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                color = SideBColors.Accent,
                                trackColor = SideBColors.Outline.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            Text(
                                text = stringResource(
                                    R.string.online_downloading_label,
                                    "${(progress * 100f).toInt()}%"
                                ),
                                style = SideBTextStyles.monoTime,
                                color = SideBColors.Accent
                            )
                        } else {
                            LinearProgressIndicator(
                                color = SideBColors.Accent,
                                trackColor = SideBColors.Outline.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            Text(
                                text = stringResource(R.string.update_dialog_preparing),
                                style = MaterialTheme.typography.labelMedium,
                                color = SideBColors.TextSecondary
                            )
                        }
                    }

                    AppUpdateDialogStage.NEEDS_INSTALL_PERMISSION -> {
                        Text(
                            text = stringResource(R.string.update_dialog_permission_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary
                        )
                    }

                    AppUpdateDialogStage.READY_TO_INSTALL -> {
                        Text(
                            text = stringResource(R.string.update_dialog_ready_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary
                        )
                    }

                    AppUpdateDialogStage.ERROR -> {
                        Text(
                            text = state.errorMessage ?: stringResource(R.string.update_error_generic),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary
                        )
                    }

                    AppUpdateDialogStage.IDLE -> Unit
                }

                if (state.stage == AppUpdateDialogStage.AVAILABLE) {
                    Text(
                        text = stringResource(R.string.update_dialog_keep_data_note),
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextMuted
                    )
                }
            }
        },
        dismissButton = {
            when (state.stage) {
                AppUpdateDialogStage.AVAILABLE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = onSkipVersion) {
                            Text(
                                text = stringResource(R.string.update_action_skip),
                                color = SideBColors.TextMuted
                            )
                        }
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = stringResource(R.string.update_action_later),
                                color = SideBColors.TextSecondary
                            )
                        }
                    }
                }

                AppUpdateDialogStage.DOWNLOADING -> {
                    TextButton(onClick = onCancelDownload) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = SideBColors.TextSecondary
                        )
                    }
                }

                AppUpdateDialogStage.NEEDS_INSTALL_PERMISSION,
                AppUpdateDialogStage.READY_TO_INSTALL,
                AppUpdateDialogStage.ERROR -> {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.update_action_later),
                            color = SideBColors.TextSecondary
                        )
                    }
                }

                AppUpdateDialogStage.IDLE -> Unit
            }
        },
        confirmButton = {
            when (state.stage) {
                AppUpdateDialogStage.AVAILABLE,
                AppUpdateDialogStage.ERROR -> {
                    Button(
                        onClick = onStartDownload,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SideBColors.Accent,
                            contentColor = SideBColors.OnAccent
                        )
                    ) {
                        Text(
                            text = stringResource(
                                if (state.stage == AppUpdateDialogStage.ERROR) {
                                    R.string.online_action_retry
                                } else {
                                    R.string.update_action_update
                                }
                            ),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                AppUpdateDialogStage.NEEDS_INSTALL_PERMISSION -> {
                    Button(
                        onClick = onOpenInstallPermission,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SideBColors.Accent,
                            contentColor = SideBColors.OnAccent
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.update_action_open_settings),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                AppUpdateDialogStage.READY_TO_INSTALL -> {
                    Button(
                        onClick = onInstallNow,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SideBColors.Accent,
                            contentColor = SideBColors.OnAccent
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.update_action_install),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                AppUpdateDialogStage.DOWNLOADING,
                AppUpdateDialogStage.IDLE -> {
                    Spacer(modifier = Modifier.height(0.dp))
                }
            }
        }
    )
}
