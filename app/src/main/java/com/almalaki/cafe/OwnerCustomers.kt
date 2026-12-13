package com.almalaki.cafe

import android.content.Intent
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/*
 * شاشة العملاء: تُستخرج من طلبات المتجر نفسه. التصنيف حسب إجمالي ما صرفه الزبون.
 */

data class OwnerCustomer(
    val key: String,
    val name: String,
    val phone: String,
    val orderCount: Int,
    val totalSpent: Double,
    val todaySpent: Double,
    val todayOrders: Int
)

private fun customerKey(order: AdminOrder): String {
    val digits = order.customerPhone.filter { it.isDigit() }
    return if (digits.length >= 6) "p:$digits" else "n:${order.customerName.trim().lowercase()}"
}

/** تاريخ اليوم بتوقيت UTC بصيغة yyyy-MM-dd، لمقارنته ببداية تاريخ الطلب من الخادم. */
fun ownerTodayUtc(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date())

fun buildOwnerCustomers(orders: List<AdminOrder>, todayUtc: String): List<OwnerCustomer> =
    orders
        .filter { it.status.lowercase() != "cancelled" }
        .groupBy { customerKey(it) }
        .filterKeys { !it.endsWith(":") }
        .map { (key, list) ->
            val today = list.filter { it.createdAt.startsWith(todayUtc) }
            OwnerCustomer(
                key = key,
                name = list.map { it.customerName.trim() }.firstOrNull { it.isNotBlank() } ?: "زبون",
                phone = list.map { it.customerPhone.trim() }.firstOrNull { it.isNotBlank() }.orEmpty(),
                orderCount = list.size,
                totalSpent = list.sumOf { it.totalAmount },
                todaySpent = today.sumOf { it.totalAmount },
                todayOrders = today.size
            )
        }
        .sortedByDescending { it.totalSpent }

private data class CustomerTier(val label: String, val color: Color)

private fun tierFor(rank: Int): CustomerTier? = when (rank) {
    0 -> CustomerTier("عميل مميز", Color(0xFFD4AF37))
    1 -> CustomerTier("عميل ممتاز", Color(0xFF9AA3AD))
    2 -> CustomerTier("عميل جيد جداً", Color(0xFFB87333))
    else -> null
}

private val CustInk = Color(0xFF1F2A24)
private val CustMuted = Color(0xFF6B756F)
private val CustGreen = Color(0xFF13805F)
private val CustCard = Color(0xFFFFFFFF)
private val CustLine = Color(0xFFE6E9E4)

@Composable
fun OwnerCustomersPanel(orders: List<AdminOrder>) {
    val context = LocalContext.current
    val currency = LocalRoyalAppearanceSettings.current.currencyLabel
    val today = remember(orders) { ownerTodayUtc() }
    val customers = remember(orders) { buildOwnerCustomers(orders, today) }
    val topThree = customers.take(3)
    val rest = customers.drop(3)
    val topToday = customers.filter { it.todaySpent > 0 }.sortedByDescending { it.todaySpent }.take(10)

    fun call(phone: String) {
        if (phone.isNotBlank()) {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Text("العملاء", color = CustInk, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)

        if (customers.isEmpty()) {
            CustCardBox {
                Text(
                    "لا يوجد زبائن بعد. ستظهر هنا تلقائياً من طلباتهم.",
                    color = CustMuted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
            }
            return@Column
        }

        CustSectionTitle("أفضل العملاء")
        topThree.forEachIndexed { index, customer ->
            CustomerRow(
                customer = customer,
                tier = tierFor(index),
                currency = currency,
                onClick = { call(customer.phone) }
            )
        }

        CustSectionTitle("أفضل 10 زبائن اليوم")
        CustCardBox {
            if (topToday.isEmpty()) {
                Text("لا توجد طلبات اليوم بعد.", color = CustMuted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            } else {
                topToday.forEachIndexed { index, customer ->
                    if (index > 0) Spacer(Modifier.fillMaxWidth().height(1.dp).background(CustLine))
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { call(customer.phone) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(50)).background(Color(0xFFF1F3F1)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${index + 1}", color = CustInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(customer.name, color = CustInk, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text("${customer.todayOrders} طلب اليوم", color = CustMuted, fontSize = 12.sp)
                        }
                        Text("${"%,.0f".format(customer.todaySpent)} $currency", color = CustGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (rest.isNotEmpty()) {
            CustSectionTitle("كل العملاء")
            rest.forEach { customer ->
                CustomerRow(customer = customer, tier = null, currency = currency, onClick = { call(customer.phone) })
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CustomerRow(customer: OwnerCustomer, tier: CustomerTier?, currency: String, onClick: () -> Unit) {
    CustCardBox {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onClick() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (tier != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(74.dp)) {
                    Text("★", color = tier.color, fontSize = 26.sp)
                    Text(tier.label, color = tier.color, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(customer.name, color = CustInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(customer.phone.ifBlank { "بدون رقم هاتف" }, color = CustMuted, fontSize = 12.sp, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${"%,.0f".format(customer.totalSpent)} $currency", color = CustGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("${customer.orderCount} طلب", color = CustMuted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun CustSectionTitle(text: String) {
    Text(text, color = CustInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
}

@Composable
private fun CustCardBox(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CustCard)
            .border(1.dp, CustLine, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        content()
    }
}
