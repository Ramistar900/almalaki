package com.almalaki.cafe

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * هيكل واجهة المالك الفاتح: ترويسة علوية وشريط تنقل سفلي، بالألوان نفسها في التصميم.
 */

val OwnerIvory = Color(0xFFF7F4EC)
val OwnerShellInk = Color(0xFF1F2A24)
val OwnerShellMuted = Color(0xFF6B756F)
val OwnerShellGreen = Color(0xFF13805F)
private val OwnerShellLine = Color(0xFFE6E9E4)

@Composable
fun OwnerTopHeader(
    title: String,
    subtitle: String,
    onMore: () -> Unit,
    onLogout: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        OwnerIconButton(text = "خروج", onClick = onLogout)
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, color = OwnerShellInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = OwnerShellMuted, fontSize = 12.sp)
        }
        OwnerIconButton(text = "☰", onClick = onMore)
    }
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(OwnerShellLine))
}

@Composable
fun OwnerBottomNav(
    selected: AdminSection,
    onSelect: (AdminSection) -> Unit,
    onMore: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().background(Color.White)) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(OwnerShellLine))
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            OwnerNavItem(RoyalIcon.MENU, "المزيد", false) { onMore() }
            OwnerNavItem(RoyalIcon.PROFILE, "العملاء", selected == AdminSection.CUSTOMERS) { onSelect(AdminSection.CUSTOMERS) }
            OwnerNavItem(RoyalIcon.PRODUCTS, "المنتجات", selected == AdminSection.PRODUCTS || selected == AdminSection.INTERFACE_SETTINGS) {
                onSelect(AdminSection.PRODUCTS)
            }
            OwnerNavItem(RoyalIcon.ORDERS, "الطلبات", selected == AdminSection.ORDERS) { onSelect(AdminSection.ORDERS) }
            OwnerNavItem(RoyalIcon.HOME, "الرئيسية", selected == AdminSection.HOME) { onSelect(AdminSection.HOME) }
        }
    }
}

@Composable
private fun OwnerNavItem(icon: RoyalIcon, label: String, active: Boolean, onClick: () -> Unit) {
    val tint = if (active) OwnerShellGreen else OwnerShellMuted
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }.padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 3.dp)
                .clip(RoundedCornerShape(50))
                .background(if (active) OwnerShellGreen else Color.Transparent)
        )
        Spacer(Modifier.height(4.dp))
        RoyalIconButton(
            icon = icon,
            contentDescription = label,
            size = 24.dp,
            onClick = {},
            interactive = false,
            tint = tint
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun OwnerIconButton(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = OwnerShellInk,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFEEF0EE))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}
