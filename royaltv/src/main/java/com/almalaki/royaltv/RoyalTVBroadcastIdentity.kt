package com.almalaki.royaltv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Wrapper only: visual identity itself is rendered by the shared Android Views component.
 */
@Composable
fun RoyalTVBroadcastIdentity(
    newsText: String? = null,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(context) {
        RoyalTVTickerManager.initialize(context)
        RoyalTVBroadcastSettings.initialize(context)
    }
    val managedNews by RoyalTVTickerManager.text.collectAsState()
    val tickerEnabled by RoyalTVBroadcastSettings.tickerEnabled.collectAsState()
    val identityEnabled by RoyalTVBroadcastSettings.identityEnabled.collectAsState()
    val sportsMode by RoyalTVBroadcastSettings.sportsMode.collectAsState()
    val logoEnabled by RoyalTVBroadcastSettings.logoEnabled.collectAsState()
    val clockEnabled by RoyalTVBroadcastSettings.clockEnabled.collectAsState()
    val dateEnabled by RoyalTVBroadcastSettings.dateEnabled.collectAsState()
    val liveEnabled by RoyalTVBroadcastSettings.liveEnabled.collectAsState()
    val liveText by RoyalTVBroadcastSettings.liveText.collectAsState()
    val logoSize by RoyalTVBroadcastSettings.logoSizePercent.collectAsState()
    val tickerSize by RoyalTVBroadcastSettings.tickerSizePercent.collectAsState()
    val logoUri by RoyalTVBroadcastSettings.logoUri.collectAsState()
    val region by RoyalTVBroadcastSettings.regionLabel.collectAsState()
    val text = newsText ?: managedNews

    AndroidView(
        modifier = modifier,
        factory = { RoyalTVBroadcastIdentityView(it) },
        update = { view -> view.refresh(text) }
    )
}
