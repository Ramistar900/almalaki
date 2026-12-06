package com.almalaki.royaltv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val PairingGold = Color(0xFFD4AF37)
private val PairingBlack = Color(0xFF050609)
private val PairingPanel = Color(0xFF121820)
private val PairingText = Color(0xFFF5F0E5)

@Composable
fun RoyalTVDeviceActivationScreen(
    deviceId: String,
    onActivate: suspend (String) -> Unit,
    onActivated: () -> Unit,
    onStartAsSecondary: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var activationCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var dialogOpen by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("اربط هذا التلفاز بمتجرك لعرض محتوى المتجر والتحكم به.") }
    var failed by remember { mutableStateOf(false) }

    if (dialogOpen) {
        AlertDialog(
            onDismissRequest = { if (!busy) dialogOpen = false },
            title = {
                Text("ربط التلفاز بالمتجر", color = PairingGold, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "أدخل رمز المالك الدائم الصادر من تطبيق الملكي. كل رمز مخصص لتلفاز واحد فقط.",
                        color = PairingText
                    )
                    OutlinedTextField(
                        value = activationCode,
                        onValueChange = {
                            activationCode = it.filter { ch -> ch.isLetterOrDigit() }.take(64).uppercase()
                            failed = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        label = { Text("رمز متجر المالك") },
                        placeholder = { Text("ROYAL-STORE-XXXX-XXXX-...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                    )
                    if (failed) {
                        Text(status, color = Color(0xFFFF7777), fontSize = 13.sp)
                    }
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.CenterHorizontally).height(24.dp),
                            color = PairingGold,
                            strokeWidth = 2.dp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        val code = activationCode.trim().uppercase()
                        if (!code.matches(Regex("^ROYALSTORE[A-HJ-NP-Z2-9]{32}$"))) {
                            failed = true
                            status = "الرمز غير مكتمل. أدخل رمز المتجر الدائم الظاهر في تطبيق الملكي."
                        } else {
                            busy = true
                            failed = false
                            status = "جارٍ التحقق من الرمز وربط التلفاز..."
                            scope.launch {
                                try {
                                    onActivate(code)
                                    status = "تم ربط التلفاز بنجاح."
                                    dialogOpen = false
                                    onActivated()
                                } catch (error: Exception) {
                                    failed = true
                                    status = error.message ?: "تعذر ربط التلفاز. حاول مجددًا."
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    }
                ) {
                    Text("ربط المتجر", color = PairingGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = { dialogOpen = false }
                ) {
                    Text("إلغاء", color = PairingText)
                }
            },
            containerColor = PairingPanel
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF071014), PairingBlack, Color(0xFF10151C))
                )
            )
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .background(PairingPanel, RoundedCornerShape(24.dp))
                .border(1.dp, PairingGold.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "ROYAL TV",
                color = PairingGold,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "هذا التلفاز غير مرتبط بمتجر",
                color = PairingText,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "اطلب رمز الربط من مالك المتجر داخل تطبيق الملكي، ثم اضغط الزر لإدخاله. سيُربط هذا التلفاز بمتجر المالك صاحب الرمز فقط.",
                color = PairingText.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = "معرّف هذا الجهاز: $deviceId",
                color = PairingGold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    activationCode = ""
                    failed = false
                    status = "أدخل رمز المالك الصادر من تطبيق الملكي."
                    dialogOpen = true
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PairingGold,
                    contentColor = PairingBlack
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("يرجى الربط مع المتجر", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onStartAsSecondary,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF173C43),
                    contentColor = PairingText
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("هذه شاشة تابعة — الاقتران بالشاشة الأساسية", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = status,
                color = if (failed) Color(0xFFFF7777) else PairingText.copy(alpha = 0.9f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
