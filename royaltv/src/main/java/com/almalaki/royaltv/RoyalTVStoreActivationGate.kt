package com.almalaki.royaltv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val StoreActivationGold = Color(0xFFD4AF37)
private val StoreActivationText = Color(0xFFF5F0E5)

@Composable
internal fun RoyalTVStoreActivationDialog(
    onDismiss: () -> Unit,
    onActivate: suspend (String) -> Unit,
    onActivated: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("تنشيط المتجر", color = StoreActivationGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("أدخل رمز المتجر الدائم الصادر من تطبيق الملكي. يُربط تلفاز واحد فقط بهذا الرمز.", color = StoreActivationText)
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it.filter(Char::isLetterOrDigit).take(64).uppercase()
                        error = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    label = { Text("رمز متجر المالك") },
                    placeholder = { Text("ROYAL-STORE-…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                )
                if (error.isNotBlank()) Text(error, color = Color(0xFFFF7777), fontSize = 12.sp)
                if (busy) CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    color = StoreActivationGold,
                    strokeWidth = 2.dp
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val normalized = code.trim().uppercase()
                if (!normalized.matches(Regex("^ROYALSTORE[A-HJ-NP-Z2-9]{32}$"))) {
                    error = "الرمز غير مكتمل أو غير صحيح."
                    return@TextButton
                }
                busy = true
                scope.launch {
                    try {
                        onActivate(normalized)
                        onActivated()
                    } catch (failure: Exception) {
                        error = failure.message ?: "تعذر تنشيط المتجر. حاول مجددًا."
                    } finally {
                        busy = false
                    }
                }
            }) { Text("تنشيط وربط التلفاز", color = StoreActivationGold, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("إلغاء", color = StoreActivationText) }
        }
    )
}

@Composable
internal fun RoyalTVStoreLockedTile(title: String) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD90A1016), androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .border(1.dp, StoreActivationGold.copy(alpha = 0.72f), androidx.compose.foundation.shape.RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, color = StoreActivationGold, fontWeight = FontWeight.Bold)
            Text(
                "يرجى تنشيط المتجر أولاً",
                color = StoreActivationText,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontSize = 13.sp
            )
        }
    }
}
