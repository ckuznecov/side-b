package app.sideb.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors

@Composable
fun SideBBottomNavBar(
    selectedTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenSearch: () -> Unit
) {
    val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(topShape)
            .background(SideBColors.SurfaceCard)
            .topRoundedOutline(cornerRadius = 24.dp, color = SideBColors.Outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BottomNavItem(
                label = stringResource(R.string.tab_tracks),
                icon = SideBIcons.QueueMusic,
                selected = selectedTab == LibraryTab.TRACKS,
                onClick = { onSelectTab(LibraryTab.TRACKS) },
                modifier = Modifier.weight(1f)
            )

            BottomNavItem(
                label = stringResource(R.string.tab_playlists),
                icon = SideBIcons.PlaylistPlay,
                selected = selectedTab == LibraryTab.PLAYLISTS,
                onClick = { onSelectTab(LibraryTab.PLAYLISTS) },
                modifier = Modifier.weight(1f)
            )

            BottomNavItem(
                label = stringResource(R.string.tab_settings),
                icon = SideBIcons.Settings,
                selected = selectedTab == LibraryTab.SETTINGS,
                onClick = { onSelectTab(LibraryTab.SETTINGS) },
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SideBColors.SurfaceElevated)
                    .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenSearch),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SideBIcons.Search,
                    contentDescription = stringResource(R.string.search_title),
                    tint = SideBColors.TextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = if (selected) SideBColors.AccentDim else Color.Transparent
    val contentColor = if (selected) SideBColors.Accent else SideBColors.TextSecondary

    Column(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BottomSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(SideBColors.Background)
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(topShape)
                .background(SideBColors.SurfaceCard)
                .topRoundedOutline(cornerRadius = 24.dp, color = SideBColors.Outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SideBColors.Background)
                        .border(1.dp, SideBColors.Accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .padding(start = 14.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = SideBIcons.Search,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(20.dp)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.titleMedium,
                                color = SideBColors.TextMuted,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                color = SideBColors.TextPrimary
                            ),
                            cursorBrush = SolidColor(SideBColors.Accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { keyboardController?.hide() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }

                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = SideBIcons.Close,
                                contentDescription = null,
                                tint = SideBColors.TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SideBColors.SurfaceElevated)
                        .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
                        .clickable {
                            keyboardController?.hide()
                            onClose()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SideBIcons.Close,
                        contentDescription = null,
                        tint = SideBColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

fun Modifier.topRoundedOutline(
    cornerRadius: Dp,
    color: Color,
    strokeWidth: Dp = 1.dp
): Modifier = drawBehind {
    val strokePx = strokeWidth.toPx()
    val halfStroke = strokePx / 2f
    val r = cornerRadius.toPx().coerceAtMost(size.width / 2f)
    val path = Path().apply {
        moveTo(halfStroke, r)
        arcTo(
            rect = Rect(halfStroke, halfStroke, r * 2f - halfStroke, r * 2f - halfStroke),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(size.width - r, halfStroke)
        arcTo(
            rect = Rect(
                size.width - r * 2f + halfStroke,
                halfStroke,
                size.width - halfStroke,
                r * 2f - halfStroke
            ),
            startAngleDegrees = 270f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokePx)
    )
}
