package com.almalaki.cafe

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * شاشة إضافة / تعديل المنتج بالتصميم الجديد.
 * الحقول المحفوظة الآن: الاسم، السعر، التصنيف، الصورة، الحذف، الحفظ.
 * الوصف والتوفر والكمية والشارات والخصومات معروضة للتصميم، ولن تُحفظ قبل المرحلة الثانية.
 */

private val EditInk = Color(0xFF1F2A24)
private val EditMuted = Color(0xFF6B756F)
private val EditGreen = Color(0xFF13805F)
private val EditCard = Color(0xFFFFFFFF)
private val EditLine = Color(0xFFE6E9E4)
private val EditRed = Color(0xFFC0392B)

@Composable
fun OwnerProductEditorDesign(
    restaurantName: String,
    name: String,
    category: String,
    price: String,
    selectedImageUri: Uri?,
    editingProduct: Product?,
    categories: List<String>,
    loading: Boolean,
    onNameChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onPickImage: () -> Unit,
    onSaveProduct: () -> Unit,
    onCancelEdit: () -> Unit,
    onDeleteProduct: () -> Unit
) {
    val canSave = !loading && name.isNotBlank() && price.isNotBlank() && category.isNotBlank()

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // الرأس
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            EditPill(
                text = if (loading) "جارٍ الحفظ..." else "حفظ التغييرات",
                filled = true,
                onClick = { if (canSave) onSaveProduct() }
            )
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    if (editingProduct == null) "إضافة منتج" else "تعديل المنتج",
                    color = EditInk, fontSize = 17.sp, fontWeight = FontWeight.Bold
                )
                Text(restaurantName, color = EditMuted, fontSize = 12.sp)
            }
            EditPill(text = "رجوع", onClick = onCancelEdit)
        }

        // بيانات المنتج الأساسية
        EditSectionTitle("بيانات المنتج الأساسية")
        EditCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFF4F1EA))
                        .clickable { onPickImage() },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        selectedImageUri != null -> Text("تم اختيار صورة المنتج", color = EditGreen, fontSize = 12.sp, textAlign = TextAlign.Center)
                        editingProduct != null && editingProduct.imageUrl.isNotBlank() -> RemoteProductImage(editingProduct.imageUrl)
                        else -> Text("أضف صورة", color = EditMuted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("تغيير الصورة", color = EditGreen, fontSize = 12.sp, modifier = Modifier.clickable { onPickImage() })
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text("اسم المنتج") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = price,
                    onValueChange = onPriceChange,
                    label = { Text("السعر (ل.س)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                CategoryPicker(
                    selected = category,
                    options = categories,
                    onSelect = onCategoryChange,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            EditCaption("وصف المنتج (قريباً)")
        }

        // حالة التوفر والكمية (للتصميم)
        EditSectionTitle("حالة التوفر والكمية")
        EditCaption("تُحفظ في المرحلة الثانية")
        EditCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditPill(text = "غير متوفر", onClick = {}, modifier = Modifier.weight(1f))
                EditPill(text = "محدود", onClick = {}, modifier = Modifier.weight(1f))
                EditPill(text = "متوفر", filled = true, onClick = {}, modifier = Modifier.weight(1f))
            }
        }

        // الشارات والعروض (للتصميم)
        EditSectionTitle("الشارات والعروض")
        EditCaption("تُحفظ في المرحلة الثانية")
        EditCard {
            EditToggleRow("شارة منتج جديد (New)", "تفعيل شارة «جديد»", "مدة الظهور: 14 يوماً")
            Spacer(Modifier.height(12.dp))
            EditToggleRow("تخفيضات وعروض الخصم", "تفعيل عرض خصم", "نسبة الخصم: 20%")
        }

        // الإجراءات
        EditPill(
            text = if (loading) "جارٍ الحفظ..." else "حفظ ونشر المنتج",
            filled = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = { if (canSave) onSaveProduct() }
        )
        if (editingProduct != null) {
            Text(
                "حذف المنتج",
                color = EditRed,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable { onDeleteProduct() }.padding(vertical = 8.dp)
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CategoryPicker(
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text("التصنيف") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().clickable { expanded = true }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun EditToggleRow(title: String, subtitle: String, detail: String) {
    var enabled by remember { mutableStateOf(true) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Switch(checked = enabled, onCheckedChange = { enabled = it })
            Text(title, color = EditInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Text(subtitle, color = EditMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Text(detail, color = EditMuted, fontSize = 12.sp)
    }
}

@Composable
private fun EditCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(EditCard)
            .border(1.dp, EditLine, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        content()
    }
}

@Composable
private fun EditSectionTitle(text: String) {
    Text(text, color = EditInk, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
}

@Composable
private fun EditCaption(text: String) {
    Text(text, color = EditMuted, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
}

@Composable
private fun EditPill(
    text: String,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Text(
        text = text,
        color = if (filled) Color.White else EditInk,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) EditGreen else Color(0xFFEEF0EE))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}
