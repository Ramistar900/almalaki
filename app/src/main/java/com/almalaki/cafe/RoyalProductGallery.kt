package com.almalaki.cafe

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import org.json.JSONArray

/** يحوّل ردّ RPC صور المنتجات إلى خريطة: معرّف المنتج -> روابط مرتبة. */
fun parseProductGalleryJson(response: String): Map<Int, List<String>> {
    val json = JSONArray(response)
    val rows = ArrayList<Triple<Int, Int, String>>()
    for (i in 0 until json.length()) {
        val item = json.getJSONObject(i)
        val url = item.optString("image_url", "").trim()
        if (url.isEmpty()) continue
        rows += Triple(item.getInt("product_id"), item.optInt("sort_order", 0), url)
    }
    return rows
        .groupBy({ it.first }, { it.second to it.third })
        .mapValues { (_, slots) -> slots.sortedBy { it.first }.map { it.second }.distinct() }
}

/** يضع الصور المتعددة في المنتجات، والصورة الأساسية أولاً دائماً. */
fun List<Product>.withGallery(gallery: Map<Int, List<String>>): List<Product> = map { product ->
    val urls = (listOf(product.imageUrl).filter { it.isNotBlank() } + gallery[product.id].orEmpty())
        .distinct()
    product.copy(imageUrls = urls)
}

/** صور المنتج مع السحب الأفقي لتغيير الصورة ونقاط تدل على الترتيب. */
@Composable
fun ProductImageGallery(
    images: List<String>,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    var index by remember(images) { mutableStateOf(0) }
    var dragTotal by remember(images) { mutableStateOf(0f) }
    val current = index.coerceIn(0, (images.size - 1).coerceAtLeast(0))

    Box(
        modifier = modifier
            .pointerInput(images) {
                detectHorizontalDragGestures(
                    onDragStart = { dragTotal = 0f },
                    onDragEnd = {
                        if (dragTotal < -60f && index < images.lastIndex) {
                            index++
                        } else if (dragTotal > 60f && index > 0) {
                            index--
                        }
                        dragTotal = 0f
                    },
                    onHorizontalDrag = { _, amount -> dragTotal += amount }
                )
            }
            .pointerInput(images) {
                detectTapGestures(onTap = { onClick?.invoke() })
            }
    ) {
        if (images.isNotEmpty()) {
            RemoteProductImage(images[current])
        }
        if (images.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                images.indices.forEach { dot ->
                    Box(
                        modifier = Modifier
                            .size(if (dot == current) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (dot == current) Color.White
                                else Color.White.copy(alpha = 0.5f)
                            )
                    )
                }
            }
        }
    }
}

/** تفاصيل المنتج مع كل صوره، تُفتح عند النقر على الصورة في البطاقة. */
@Composable
fun ProductDetailDialog(
    product: Product,
    currency: String,
    quantity: Int,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF9EC))
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                ProductImageGallery(
                    images = product.imageUrls,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE9DFC8))
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = product.name,
                    color = Color(0xFF1F2A24),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                if (product.description.isNotBlank()) {
                    Text(
                        text = product.description,
                        color = Color(0xFF4B5651),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Text(
                    text = "%,.0f $currency".format(product.effectivePrice),
                    color = Color(0xFF13805F),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuantityButton(text = "−", onClick = onRemove)
                    Text(
                        text = quantity.toString(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    QuantityButton(text = "+", onClick = onAdd)
                }
            }
        }
    }
}

@Composable
private fun QuantityButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(0xFFE9DFC8))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1F2A24))
    }
}
