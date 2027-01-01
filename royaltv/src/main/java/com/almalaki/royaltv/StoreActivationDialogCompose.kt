package com.almalaki.royaltv

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * نافذة تنشيط المتجر. لا يوجد نجاح/فشل بنتيجة مرجعة: redeemActivationCode
 * ترمي استثناءً عند الفشل، ورسالته عربية وصالحة للعرض مباشرة.
 */
@Composable
fun StoreActivationDialogCompose(
    onDismiss: () -> Unit,
    onStoreActivated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inputFocusRequester = remember { FocusRequester() }

    var activationCode by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { inputFocusRequester.requestFocus() }
    }

    fun submitActivation() {
        if (isSubmitting) return
        val trimmedCode = activationCode.trim()
        if (trimmedCode.isEmpty()) {
            errorMessage = "يرجى إدخال كود التنشيط أولاً"
            return
        }

        isSubmitting = true
        errorMessage = null

        scope.launch {
            try {
                RoyalTVDeviceAuthManager.redeemActivationCode(
                    context = context,
                    activationCode = trimmedCode
                )
                onStoreActivated()
                onDismiss()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: IOException) {
                errorMessage = "لا يوجد اتصال بالإنترنت، تحقق من الشبكة وحاول مرة أخرى"
            } catch (e: IllegalArgumentException) {
                errorMessage = e.message ?: "كود التنشيط غير صحيح"
            } catch (e: Exception) {
                errorMessage = "حدث خطأ في الاتصال بالخادم، يرجى المحاولة مجدداً"
            } finally {
                isSubmitting = false
            }
        }
    }

    Dialog(onDismissRequest = { if (!isSubmitting) onDismiss() }) {
        Column(
            modifier = Modifier
                .width(350.dp)
                .royalFocusContainer(
                    shape = RoundedCornerShape(20.dp),
                    focusScale = 1.0f,
                    normalBorderColor = RoyalColors.GoldClassic,
                    normalBorderWidth = 1.8.dp
                )
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "تنشيط المتجر",
                color = RoyalColors.GoldBright,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "أدخل كود التفعيل الخاص بمتجرك لعرض أقسام جديدنا والعروض والطلبات",
                color = RoyalColors.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = activationCode,
                onValueChange = {
                    activationCode = it
                    errorMessage = null
                },
                singleLine = true,
                enabled = !isSubmitting,
                placeholder = {
                    Text(
                        text = "أدخل كود التنشيط هنا",
                        color = RoyalColors.TextHint,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = RoyalColors.TextPrimary,
                    unfocusedTextColor = RoyalColors.TextPrimary,
                    focusedBorderColor = RoyalColors.GoldBright,
                    unfocusedBorderColor = RoyalColors.GoldBorderSubtle,
                    cursorColor = RoyalColors.GoldBright
                ),
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submitActivation() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(inputFocusRequester)
            )

            errorMessage?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = msg,
                    color = RoyalColors.StatusError,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .royalFocusContainer(
                            shape = RoundedCornerShape(50.dp),
                            focusScale = 1.06f,
                            normalBg = RoyalColors.SurfacePill,
                            focusedBg = RoyalColors.SurfacePillFocused
                        )
                        .clip(RoundedCornerShape(50.dp))
                        .clickable(enabled = !isSubmitting) { submitActivation() }
                ) {
                    Text(
                        text = if (isSubmitting) "جاري التحقق..." else "تفعيل الآن",
                        color = RoyalColors.GoldBright,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .royalFocusContainer(
                            shape = RoundedCornerShape(50.dp),
                            focusScale = 1.06f,
                            normalBg = RoyalColors.SurfacePill,
                            focusedBg = RoyalColors.SurfacePillFocused
                        )
                        .clip(RoundedCornerShape(50.dp))
                        .clickable(enabled = !isSubmitting) { onDismiss() }
                ) {
                    Text(
                        text = "إلغاء",
                        color = RoyalColors.TextPrimary,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
