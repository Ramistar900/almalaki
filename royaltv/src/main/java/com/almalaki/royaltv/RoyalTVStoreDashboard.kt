package com.almalaki.royaltv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

private val StoreGold = Color(0xFFD4AF37)
private val StorePanel = Color(0xFF121820)
private val StoreText = Color(0xFFF5F0E5)

@Composable
fun RoyalTVStoreDashboardOverlay(
    snapshot: RoyalTVStoreSnapshot?,
    syncError: String?,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF505070B))
            .padding(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (snapshot?.logoUrl != null) {
                    RoyalTVRemoteImage(
                        url = snapshot.logoUrl,
                        modifier = Modifier.width(72.dp).height(72.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        snapshot?.restaurantName ?: "بيانات المتجر",
                        color = StoreGold,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        snapshot?.newsText?.takeIf { it.isNotBlank() }
                            ?: "محتوى المتجر المتصل بتطبيق الملكي",
                        color = StoreText,
                        fontSize = 15.sp
                    )
                }
                Button(onClick = onClose) { Text("إغلاق") }
            }

            if (syncError != null) {
                Text(syncError, color = Color(0xFFFF8A80), fontSize = 14.sp)
            }

            if (snapshot == null) {
                Text("جارٍ تحميل بيانات المتجر من الخادم...", color = StoreText)
            } else {
                Text(
                    "المنتجات والتصنيفات",
                    color = StoreGold,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                if (snapshot.sections.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        snapshot.sections.filter { it.enabled }.take(5).forEach { section ->
                            Text(
                                section.title,
                                color = StoreText,
                                modifier = Modifier
                                    .background(StorePanel, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                if (snapshot.products.isEmpty()) {
                    Text("لا توجد منتجات منشورة لهذا المتجر حالياً.", color = StoreText)
                } else {
                    snapshot.products.forEach { product ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = StorePanel),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (
                                    product.imageUrl.startsWith("https://") ||
                                    product.isFeatured ||
                                    product.isNewNow() ||
                                    product.hasDiscount ||
                                    !product.isAvailable
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(76.dp)
                                            .height(76.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF0E1116))
                                    ) {
                                        if (product.imageUrl.startsWith("https://")) {
                                            RoyalTVRemoteImage(
                                                url = product.imageUrl,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "ROYAL",
                                                    color = StoreGold,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        RoyalTVProductBadges(product)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(product.name, color = StoreText, fontWeight = FontWeight.Bold)
                                    if (product.category.isNotBlank()) {
                                        Text(product.category, color = StoreGold, fontSize = 13.sp)
                                    }
                                    if (product.description.isNotBlank()) {
                                        Text(product.description, color = StoreText.copy(alpha = 0.75f), fontSize = 12.sp)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    String.format(java.util.Locale.US, "%.2f", product.price),
                                    color = StoreGold,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Text(
                    "طلبات المتجر",
                    color = StoreGold,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                if (snapshot.orders.isEmpty()) {
                    Text("لا توجد طلبات حالياً.", color = StoreText)
                } else {
                    snapshot.orders.forEach { order ->
                        val items = snapshot.orderItems.filter { it.orderId == order.id }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = StorePanel),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "طلب #${order.number}",
                                        color = StoreGold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(order.status, color = StoreText)
                                }
                                Text(
                                    listOf(order.customerName, order.fulfillmentType)
                                        .filter { it.isNotBlank() }.joinToString(" • "),
                                    color = StoreText,
                                    fontSize = 13.sp
                                )
                                items.forEach { item ->
                                    Text(
                                        "${item.name} × ${item.quantity}",
                                        color = StoreText.copy(alpha = 0.85f),
                                        fontSize = 12.sp
                                    )
                                }
                                Text(
                                    "الإجمالي: ${String.format(java.util.Locale.US, "%.2f", order.total)}",
                                    color = StoreGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Text(
                    "آخر مزامنة: ${snapshot.syncedAt}",
                    modifier = Modifier.fillMaxWidth(),
                    color = StoreText.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.End
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}


@Composable
private fun RoyalTVRemoteImage(
    url: String,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(url).openConnection().apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                }
                connection.getInputStream().use { stream -> BitmapFactory.decodeStream(stream) }
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.background(StorePanel, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("ROYAL", color = StoreGold, fontSize = 10.sp)
        }
    }
}
