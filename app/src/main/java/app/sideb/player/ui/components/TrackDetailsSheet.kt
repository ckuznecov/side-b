package app.sideb.player.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.sideb.player.data.formatDuration
import app.sideb.player.data.formatFileSize
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTextStyles

data class TrackDetailsInfo(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val folderPath: String,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackDetailsSheet(
    info: TrackDetailsInfo,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Сведения о файле",
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.5.dp, color = SideBColors.Outline.copy(alpha = 0.65f))
            Spacer(modifier = Modifier.height(14.dp))

            val cardShape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(SideBColors.SurfaceRecessed)
                    .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.5f), cardShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DetailRow("Название", info.title.ifBlank { "Без названия" })
                DetailDivider()
                DetailRow("Исполнитель", info.artist.ifBlank { "Неизвестный исполнитель" })
                DetailDivider()
                DetailRow("Альбом", info.album.ifBlank { "Без альбома" })
                DetailDivider()
                DetailRow("Длительность", formatDuration(info.durationMs), monoValue = true)
                DetailDivider()
                DetailRow("Папка", info.folderPath.ifBlank { "Неизвестно" })
                DetailDivider()
                DetailRow("Размер", formatFileSize(info.sizeBytes), monoValue = true)
            }
        }
    }
}

@Composable
private fun DetailDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = SideBColors.Outline.copy(alpha = 0.45f)
    )
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    monoValue: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label.uppercase(),
            style = SideBTextStyles.monoMicro,
            color = SideBColors.TextMuted
        )
        Text(
            text = value,
            style = if (monoValue) SideBTextStyles.monoTime else MaterialTheme.typography.bodyMedium,
            color = SideBColors.TextPrimary
        )
    }
}

fun shareAudioTrack(context: Context, trackUri: Uri, title: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "audio/*"
        putExtra(Intent.EXTRA_STREAM, trackUri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(sendIntent, "Поделиться треком")
    runCatching { context.startActivity(chooser) }
}
