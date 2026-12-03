package com.almalaki.cafe

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

@Composable
fun OwnerRestaurantCodeDialog(
    restaurantName: String,
    joinCode: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val gold = Color(0xFFD4AF37)
    val qrBitmap = remember(joinCode) {
        runCatching {
            val matrix = QRCodeWriter().encode(joinCode, BarcodeFormat.QR_CODE, 640, 640)
            val pixels = IntArray(640 * 640) { index ->
                val x = index % 640
                val y = index / 640
                if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
            }
            Bitmap.createBitmap(pixels, 640, 640, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF111111),
        title = {
            Text("رمز متجرك", color = gold, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(restaurantName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "رمز QR لربط متجر $restaurantName",
                        modifier = Modifier.size(220.dp).background(Color.White).padding(8.dp)
                    )
                } else {
                    Text("تعذر إنشاء رمز QR", color = Color.White)
                }
                Text("الرمز النصي للمتجر", color = gold, fontWeight = FontWeight.Bold)
                Text(
                    text = joinCode.ifBlank { "رمز المتجر غير متاح" },
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    "يمكن للزبون مسح QR أو نسخ الرمز وإدخاله في حقل «يرجى الربط».",
                    color = Color(0xFFBDBDBD),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("رمز المتجر", joinCode))
                        Toast.makeText(context, "تم نسخ رمز المتجر", Toast.LENGTH_SHORT).show()
                    },
                    enabled = joinCode.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color.Black)
                ) {
                    Text("نسخ الرمز", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "رمز ربط متجر $restaurantName:\n$joinCode")
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "مشاركة رمز المتجر"))
                    },
                    enabled = joinCode.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("مشاركة الرمز", color = gold)
                }
                Spacer(Modifier.height(2.dp))
                androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("إغلاق", color = gold)
                }
            }
        }
    )
}
