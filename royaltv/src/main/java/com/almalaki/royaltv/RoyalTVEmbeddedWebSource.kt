package com.almalaki.royaltv

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Opens web sources in the device's installed app or external browser.
 * ROYAL TV does not embed web content in a WebView.
 */
@Composable
internal fun RoyalTVExternalSourceLauncher(
    url: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val intent = remember(url) { Intent(Intent.ACTION_VIEW, Uri.parse(url)) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "سيتم فتح هذا المصدر في تطبيقه أو المتصفح الخارجي",
            color = Color.White
        )
        Text(
            text = url,
            color = Color(0xFFD6B45C),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 10.dp, bottom = 16.dp)
        )
        TextButton(
            onClick = {
                if (
                    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M &&
                    !Settings.canDrawOverlays(context)
                ) {
                    val permissionIntent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    runCatching { context.startActivity(permissionIntent) }
                    Toast.makeText(
                        context,
                        "اسمح لـ ROYAL TV بالظهور فوق التطبيقات، ثم ارجع واضغط فتح المصدر مرة أخرى.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    runCatching {
                        val overlayIntent = Intent(
                            context,
                            RoyalTVBroadcastOverlayService::class.java
                        ).setAction(RoyalTVBroadcastOverlayService.ACTION_START)
                        context.startService(overlayIntent)
                        context.startActivity(intent)
                    }.onFailure {
                        Toast.makeText(
                            context,
                            "تعذر فتح المصدر أو تشغيل الهوية العائمة",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        ) {
            Text("فتح المصدر", color = Color(0xFFD6B45C))
        }
    }
}
