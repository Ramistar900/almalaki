package com.almalaki.royaltv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun RoyalTVIcon(
    name: String,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val image: ImageVector = when (name) {
        "bluetooth" -> Icons.Filled.Bluetooth
        "wifi" -> Icons.Filled.Wifi
        "security" -> Icons.Filled.Security
        "tv" -> Icons.Filled.Tv
        "sync" -> Icons.Filled.Sync
        "tune" -> Icons.Filled.Tune
        "backup" -> Icons.Filled.Backup
        "sleep" -> Icons.Filled.Bedtime
        "appearance" -> Icons.Filled.Brightness4
        "cast" -> Icons.Filled.Cast
        "share" -> Icons.Filled.Share
        "close" -> Icons.Filled.Close
        "back" -> Icons.Filled.ArrowBack
        "exit" -> Icons.Filled.ExitToApp
        "chevron" -> Icons.Filled.ChevronLeft
        "settings" -> Icons.Filled.Settings
        "play" -> Icons.Filled.PlayArrow
        "favorite" -> Icons.Filled.Favorite
        "favorite_outline" -> Icons.Filled.FavoriteBorder
        "fullscreen" -> Icons.Filled.Fullscreen
        "fullscreen_exit" -> Icons.Filled.FullscreenExit
        else -> Icons.Filled.Settings
    }
    Icon(imageVector = image, contentDescription = contentDescription, tint = tint, modifier = modifier)
}

@Composable
internal fun RoyalTVIconLabel(
    text: String,
    icon: String,
    modifier: Modifier = Modifier,
    color: Color,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    iconSize: Dp = 18.dp,
    spacing: Dp = 6.dp
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing)
    ) {
        RoyalTVIcon(icon, color, Modifier.size(iconSize), contentDescription = null)
        Text(text = text, color = color, fontSize = fontSize, fontWeight = fontWeight)
    }
}
