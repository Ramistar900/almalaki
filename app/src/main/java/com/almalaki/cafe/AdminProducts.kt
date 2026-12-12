package com.almalaki.cafe

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ProductEditor(
    name: String,
    category: String,
    price: String,
    selectedImageUri: Uri?,
    editingProductId: Int?,
    loading: Boolean,
    onNameChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onPickImage: () -> Unit,
    onSaveProduct: () -> Unit,
    onCancelEdit: () -> Unit
) {
    Column {
        SectionTitle(
            if (editingProductId == null)
                "إضافة منتج"
            else
                "تعديل المنتج"
        )

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("اسم المنتج") }
        ,
            colors = royalOutlinedTextFieldColors()
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = category,
            onValueChange = onCategoryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("التصنيف") }
        ,
            colors = royalOutlinedTextFieldColors()
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = price,
            onValueChange = onPriceChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("السعر بالليرة السورية") }
        ,
            colors = royalOutlinedTextFieldColors()
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onPickImage,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (selectedImageUri == null)
                    "📷 اختيار صورة المنتج"
                else
                    "✅ تم اختيار صورة المنتج"
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onSaveProduct,
                enabled = !loading,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AdminGold,
                    contentColor = AdminBlack
                )
            ) {
                Text(
                    if (loading) "جاري..."
                    else if (editingProductId == null) "إضافة المنتج"
                    else "حفظ التعديل"
                )
            }

            if (editingProductId != null) {
                OutlinedButton(
                    onClick = onCancelEdit,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("إلغاء")
                }
            }
        }
    }
}

@Composable
fun ProductRow(
    product: Product,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    accessToken: String,
    restaurantId: String,
    onControlsSaved: () -> Unit
) {
    var showControls by remember(product.id) { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AdminPanel)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Text(
                product.name,
                color = AdminCream,
                fontSize = 18.sp
            )

            Text(
                "${product.category} • ${formatPrice(product.price)}",
                color = AdminGold
            )
            if (product.discountEnabled && product.discountPercent > 0) {
                Text("خصم ${product.discountPercent.toInt()}%", color = AdminGold)
            }
            Text(
                when {
                    !product.isAvailable -> "غير متوفر"
                    product.stockQuantity == null -> "المخزون: غير محدود"
                    else -> "المخزون: ${product.stockQuantity}"
                },
                color = AdminCream,
                fontSize = 13.sp
            )
            if (product.description.isNotBlank()) {
                Text(product.description, color = AdminCream, fontSize = 12.sp)
            }

            if (product.imageUrl.isNotEmpty()) {
                Text(
                    "📷 توجد صورة للمنتج",
                    color = AdminCream,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

                        Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("تعديل")
                }

                OutlinedButton(
                    onClick = { showControls = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("التوفر والخصم")
                }
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("حذف", color = Color.Red)
                }
            }
        }
    }
    if (showControls) {
        ProductControlsDialog(
            product = product,
            accessToken = accessToken,
            restaurantId = restaurantId,
            onDismiss = { showControls = false },
            onSaved = {
                showControls = false
                onControlsSaved()
            }
        )
    }
}


@Composable
private fun ProductControlsDialog(
    product: Product,
    accessToken: String,
    restaurantId: String,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var description by remember(product.id) { mutableStateOf(product.description) }
    var status by remember(product.id) { mutableStateOf(product.availabilityStatus) }
    var stock by remember(product.id) { mutableStateOf(product.stockQuantity?.toString().orEmpty()) }
    var discountEnabled by remember(product.id) { mutableStateOf(product.discountEnabled) }
    var discount by remember(product.id) { mutableStateOf(product.discountPercent.toString()) }
    var isNew by remember(product.id) { mutableStateOf(product.isNew) }
    var statusMenu by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text("إعدادات المنتج") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف المنتج") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = royalOutlinedTextFieldColors()
                )
                Box {
                    OutlinedButton(onClick = { statusMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            when (status) {
                                "limited" -> "توفر محدود"
                                "unavailable" -> "غير متوفر"
                                else -> "متوفر"
                            }
                        )
                    }
                    DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                        DropdownMenuItem(text = { Text("متوفر") }, onClick = { status = "available"; statusMenu = false })
                        DropdownMenuItem(text = { Text("توفر محدود") }, onClick = { status = "limited"; statusMenu = false })
                        DropdownMenuItem(text = { Text("غير متوفر") }, onClick = { status = "unavailable"; statusMenu = false })
                    }
                }
                OutlinedTextField(
                    value = stock,
                    onValueChange = { if (it.all(Char::isDigit)) stock = it },
                    label = { Text("الكمية (اتركها فارغة لمخزون غير محدود)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = royalOutlinedTextFieldColors()
                )
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = isNew, onCheckedChange = { isNew = it })
                    Text("إظهار شارة جديد لمدة 7 أيام")
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = discountEnabled, onCheckedChange = { discountEnabled = it })
                    Text("تفعيل الخصم")
                }
                if (discountEnabled) {
                    OutlinedTextField(
                        value = discount,
                        onValueChange = { discount = it.filter(Char::isDigit) },
                        label = { Text("نسبة الخصم (عدد صحيح من 0 إلى 90%)") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = royalOutlinedTextFieldColors()
                    )
                }
                if (error.isNotBlank()) Text(error, color = Color.Red)
            }
        },
        confirmButton = {
            Button(
                enabled = !loading,
                onClick = {
                    val stockValue = stock.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                    val discountValue = discount.replace(',', '.').toDoubleOrNull() ?: 0.0
                    if (stock.isNotBlank() && stockValue == null) {
                        error = "أدخل كمية صحيحة."
                    } else if (status == "limited" && stockValue == null) {
                        error = "حدد كمية فعلية عند اختيار توفر محدود."
                    } else if (discountEnabled && (discountValue !in 0.0..90.0 || discountValue % 1.0 != 0.0)) {
                        error = "نسبة الخصم يجب أن تكون عددًا صحيحًا بين 0 و90."
                    } else {
                        loading = true
                        error = ""
                        Thread {
                            try {
                                updateProductControls(
                                    accessToken = accessToken,
                                    restaurantId = restaurantId,
                                    productId = product.id,
                                    description = description,
                                    availabilityStatus = status,
                                    stockQuantity = stockValue,
                                    newBadgeUntilMs = if (isNew) {
                                        product.newBadgeUntilMs?.takeIf { it > System.currentTimeMillis() }
                                            ?: System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000
                                    } else null,
                                    discountEnabled = discountEnabled,
                                    discountPercent = discountValue
                                )
                                android.os.Handler(android.os.Looper.getMainLooper()).post { onSaved() }
                            } catch (e: Exception) {
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    error = e.message ?: "تعذر حفظ إعدادات المنتج."
                                    loading = false
                                }
                            }
                        }.start()
                    }
                }
            ) { Text(if (loading) "جارٍ الحفظ..." else "حفظ") }
        },
        dismissButton = {
            TextButton(enabled = !loading, onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
