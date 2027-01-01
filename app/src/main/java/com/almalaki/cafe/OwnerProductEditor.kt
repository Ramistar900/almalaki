package com.almalaki.cafe

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import android.net.Uri
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * حالة شاشة تعديل المنتج (الحقول الإضافية). كل القيم هنا تُحفظ فعلياً مع المنتج.
 */
class ProductDraft {
    var description by mutableStateOf("")
    var availability by mutableStateOf("available")
    var stockText by mutableStateOf("")
    var newEnabled by mutableStateOf(false)
    var newDaysText by mutableStateOf("14")
    var discountEnabled by mutableStateOf(false)
    var discountText by mutableStateOf("0")
    var featured by mutableStateOf(false)

    private var loadedUntilMs: Long? = null
    private var loadedDays: Int = 14

    fun loadFrom(product: Product) {
        description = product.description
        availability = product.availability
        stockText = product.stockQuantity?.toString().orEmpty()
        newEnabled = product.isNewNow
        loadedUntilMs = product.newBadgeUntilMs
        loadedDays = 14
        newDaysText = "14"
        discountEnabled = product.discountEnabled
        discountText = product.discountPercent.toString()
        featured = product.isFeatured
    }

    fun reset() {
        description = ""
        availability = "available"
        stockText = ""
        newEnabled = false
        newDaysText = "14"
        discountEnabled = false
        discountText = "0"
        featured = false
        loadedUntilMs = null
        loadedDays = 14
    }

    fun stockValue(): Int? = stockText.trim().toIntOrNull()?.coerceAtLeast(0)

    fun newDaysValue(): Int = (newDaysText.trim().toIntOrNull() ?: 14).coerceIn(1, 365)

    fun discountValue(): Int = (discountText.trim().toIntOrNull() ?: 0).coerceIn(0, 90)

    fun toExtras(): ProductEditorExtras {
        val days = newDaysValue()
        val now = System.currentTimeMillis()
        val previous = loadedUntilMs
        val until: Long? = when {
            !newEnabled -> null
            previous != null && previous > now && days == loadedDays -> previous
            else -> now + days * 86_400_000L
        }
        val discount = discountValue()
        val discountOn = discountEnabled && discount in 1..90
        return ProductEditorExtras(
            description = description.trim(),
            availability = availability,
            stockQuantity = stockValue(),
            newBadgeUntilMs = until,
            discountEnabled = discountOn,
            discountPercent = if (discountOn) discount else 0,
            isFeatured = featured
        )
    }
}

private val EditInk = Color(0xFF1F2A24)
private val EditMuted = Color(0xFF6B756F)
private val EditGreen = Color(0xFF13805F)
private val EditCardBg = Color(0xFFFFFFFF)
private val EditLine = Color(0xFFE6E9E4)
private val EditRed = Color(0xFFC0392B)
private val EditChip = Color(0xFFEEF0EE)
private val EditDotGray = Color(0xFFB8BDB9)
private val EditDotAmber = Color(0xFFE0A526)
private val EditBlueBg = Color(0xFFE6F0FB)
private val EditBlueText = Color(0xFF2B6CB0)
private val EditRedBg = Color(0xFFFDE4E1)
private val EditYellowBg = Color(0xFFFFF6DC)
private val EditYellowLine = Color(0xFFE0A526)

@Composable
fun OwnerProductEditorDesign(
    restaurantName: String,
    name: String,
    category: String,
    price: String,
    galleryItems: List<String>,
    editingProduct: Product?,
    categories: List<String>,
    loading: Boolean,
    draft: ProductDraft,
    onNameChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: (Int) -> Unit = {},
    storeCurrencyCode: String = "SYP",
    onStoreCurrencyChange: (String) -> Unit = {},
    onSaveProduct: () -> Unit,
    onCancelEdit: () -> Unit,
    onDeleteProduct: () -> Unit
) {
    val currency = RoyalCurrencyManager.fromCode(storeCurrencyCode).symbol
    val canSave = !loading && name.isNotBlank() && price.isNotBlank() && category.isNotBlank()
    val basePrice = price.replace(",", ".").toDoubleOrNull()
    val discount = draft.discountValue()
    val stock = draft.stockValue()

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // الرأس: حفظ التغييرات، العنوان، ورجوع
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditPill(
                text = if (loading) "جارٍ الحفظ..." else "✓ حفظ التغييرات",
                filled = true,
                onClick = { if (canSave) onSaveProduct() }
            )
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(
                    if (editingProduct == null) "إضافة منتج" else "تعديل المنتج",
                    color = EditInk, fontSize = 17.sp, fontWeight = FontWeight.Bold
                )
                Text(restaurantName, color = EditMuted, fontSize = 12.sp)
            }
            Text(
                "›",
                color = EditInk,
                fontSize = 26.sp,
                modifier = Modifier.clickable { onCancelEdit() }.padding(horizontal = 6.dp)
            )
        }

        // بيانات المنتج الأساسية
        EditSectionTitle("بيانات المنتج الأساسية")
        EditCard {
            ProductGalleryEditor(
                items = galleryItems,
                onPickImage = onPickImage,
                onRemoveImage = onRemoveImage
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                colors = royalOutlinedTextFieldColors(),
                value = name,
                onValueChange = onNameChange,
                label = { Text("اسم المنتج") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("عملة المتجر", color = EditInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RoyalCurrencyManager.all.forEach { option ->
                    val selected = option.code == storeCurrencyCode
                    Text(
                        text = "${option.symbol} ${option.code}",
                        color = if (selected) Color.White else EditInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) EditInk else Color(0xFFF4F1EA), RoundedCornerShape(50))
                            .clickable { if (!selected) onStoreCurrencyChange(option.code) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            EditCaption("تغيير العملة لا يحوّل الأسعار الحالية؛ أعد إدخالها بعملة المتجر الجديدة.")
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryPicker(
                    selected = category,
                    options = categories,
                    onSelect = onCategoryChange,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    colors = royalOutlinedTextFieldColors(),
                    value = price,
                    onValueChange = onPriceChange,
                    label = { Text("السعر الأساسي ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                colors = royalOutlinedTextFieldColors(),
                value = draft.description,
                onValueChange = { draft.description = it },
                label = { Text("وصف المنتج (اختياري)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // حالة التوفر والكمية
        EditSectionTitle("حالة التوفر والكمية")
        EditCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AvailabilityPill("غير متوفر", "unavailable", EditDotGray, draft, Modifier.weight(1f))
                AvailabilityPill("محدود", "limited", EditDotAmber, draft, Modifier.weight(1f))
                AvailabilityPill("متوفر", "available", Color.White, draft, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text("الكمية المتاحة في المخزون", color = EditInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditPill(text = "+", onClick = {
                    draft.stockText = ((stock ?: 0) + 1).toString()
                })
                Text(
                    text = if (stock == null) "غير محدودة" else "$stock قطعة",
                    color = EditInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                EditPill(text = "−", onClick = {
                    draft.stockText = ((stock ?: 0) - 1).coerceAtLeast(0).toString()
                })
            }
            Spacer(Modifier.height(6.dp))
            EditCaption("يتم التحديث تلقائياً عند كل طلب. اتركها بلا رقم إن كانت غير محدودة.")
        }

        // الشارات والعروض
        EditSectionTitle("الشارات والعروض")
        EditCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Switch(
                    checked = draft.newEnabled,
                    onCheckedChange = { draft.newEnabled = it },
                    colors = greenSwitchColors()
                )
                Text("شارة منتج جديد (New)", color = EditInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            if (draft.newEnabled) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    colors = royalOutlinedTextFieldColors(),
                    value = draft.newDaysText,
                    onValueChange = { value -> draft.newDaysText = value.filter { it.isDigit() }.take(3) },
                    label = { Text("مدة ظهور الشارة (بالأيام)") },
                    trailingIcon = { Text("يوم", color = EditMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                EditCaption("ستختفي الشارة تلقائياً بعد انتهاء المدة.")
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Switch(
                    checked = draft.featured,
                    onCheckedChange = { draft.featured = it },
                    colors = greenSwitchColors()
                )
                Text("منتج مميز (★)", color = EditInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Switch(
                    checked = draft.discountEnabled,
                    onCheckedChange = { draft.discountEnabled = it },
                    colors = greenSwitchColors()
                )
                Text("تخفيضات وعروض الخصم", color = EditInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            if (draft.discountEnabled) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            colors = royalOutlinedTextFieldColors(),
                            value = draft.discountText,
                            onValueChange = { value -> draft.discountText = value.filter { it.isDigit() }.take(2) },
                            label = { Text("نسبة الخصم (%)") },
                            trailingIcon = { Text("%", color = EditMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditPill(text = "+5", onClick = { draft.discountText = (discount + 5).coerceAtMost(90).toString() })
                            EditPill(text = "−5", onClick = { draft.discountText = (discount - 5).coerceAtLeast(0).toString() })
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("السعر بعد الخصم", color = EditMuted, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                        Spacer(Modifier.height(6.dp))
                        val discountOk = discount in 1..90
                        val afterDiscount = if (basePrice != null && discountOk) Math.round(basePrice * (100 - discount)) / 100.0 else null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EditYellowBg)
                                .border(1.dp, EditYellowLine, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    !discountOk -> "أدخل نسبة 1–90"
                                    afterDiscount == null -> "أدخل السعر"
                                    else -> "${"%,.0f".format(afterDiscount)} $currency"
                                },
                                color = EditInk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        if (basePrice != null && discountOk) {
                            Text(
                                "وفرت ${"%,.0f".format(basePrice - (afterDiscount ?: basePrice))} $currency",
                                color = EditMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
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
                "🗑 حذف المنتج",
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
private fun AvailabilityPill(label: String, value: String, dot: Color, draft: ProductDraft, modifier: Modifier) {
    val selected = draft.availability == value
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) EditGreen else EditChip)
            .clickable { draft.availability = value }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(if (selected) Color.White else dot)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            color = if (selected) Color.White else EditInk,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun greenSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = EditGreen,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Color.White,
    uncheckedTrackColor = Color(0xFFD5DAD6),
    uncheckedBorderColor = Color.Transparent
)

@Composable
private fun CategoryPicker(
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        // حقل قابل للكتابة: يمكن كتابة تصنيف جديد، وزر السهم يعرض التصنيفات الموجودة.
        OutlinedTextField(
            colors = royalOutlinedTextFieldColors(),
            value = selected,
            onValueChange = onSelect,
            label = { Text("التصنيف") },
            singleLine = true,
            trailingIcon = {
                Text(
                    text = "▼",
                    color = EditMuted,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 8.dp)
                )
            },
            modifier = Modifier.fillMaxWidth()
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
private fun EditCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(EditCardBg)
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
            .background(if (filled) EditGreen else EditChip)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun SelectedProductImage(uri: Uri) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }
    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = "صورة المنتج",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    } else {
        Text("جارٍ تحميل الصورة...", color = EditMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ProductGalleryEditor(
    items: List<String>,
    onPickImage: () -> Unit,
    onRemoveImage: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { index, item ->
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF4F1EA))
            ) {
                if (item.startsWith("http")) {
                    RemoteProductImage(item)
                } else {
                    SelectedProductImage(Uri.parse(item))
                }
                Text(
                    text = "×",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(Color(0xCC000000))
                        .clickable { onRemoveImage(index) }
                        .padding(horizontal = 6.dp)
                )
            }
        }
        if (items.size < 5) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF4F1EA))
                    .clickable { onPickImage() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+ أضف صورة",
                    color = EditMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
    Text(
        text = "${items.size} / 5 صور",
        color = EditMuted,
        fontSize = 11.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}
