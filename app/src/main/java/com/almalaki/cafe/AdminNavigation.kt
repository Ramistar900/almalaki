package com.almalaki.cafe

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class OwnerNavigationEntry(
    val section: AdminSection,
    val title: String,
    val icon: RoyalIcon,
    val group: String
)

// أقسام "المزيد" في الشريط السفلي: الإعدادات ومظهر المتجر والحساب والأجهزة والتقارير
val ownerMoreSections = setOf(
    AdminSection.ACCOUNT_SETTINGS,
    AdminSection.INTERFACE_SETTINGS,
    AdminSection.ROYAL_TV_CONTROL,
    AdminSection.ROYAL_TV_DEVICES,
    AdminSection.RESERVATIONS,
    AdminSection.ARCHIVE,
    AdminSection.SALES,
    AdminSection.TOP_PRODUCTS
)

private val ownerNavigationEntries = listOf(
    OwnerNavigationEntry(AdminSection.HOME, "الرئيسية", RoyalIcon.HOME, "الرئيسية"),
    OwnerNavigationEntry(AdminSection.PRODUCTS, "المنتجات", RoyalIcon.PRODUCTS, "إدارة المتجر"),
    OwnerNavigationEntry(AdminSection.ORDERS, "الطلبات", RoyalIcon.ORDERS, "إدارة المتجر"),
    OwnerNavigationEntry(AdminSection.RESERVATIONS, "الحجوزات", RoyalIcon.RESERVATIONS, "إدارة المتجر"),
    OwnerNavigationEntry(AdminSection.ARCHIVE, "الأرشيف", RoyalIcon.ARCHIVE, "إدارة المتجر"),
    OwnerNavigationEntry(AdminSection.SALES, "المبيعات", RoyalIcon.SALES, "التقارير"),
    OwnerNavigationEntry(AdminSection.TOP_PRODUCTS, "الأكثر طلباً", RoyalIcon.TOP_PRODUCTS, "التقارير"),
    OwnerNavigationEntry(AdminSection.ACCOUNT_SETTINGS, "الحساب والأمان", RoyalIcon.PROFILE, "الإعدادات"),
    OwnerNavigationEntry(AdminSection.INTERFACE_SETTINGS, "مظهر المتجر", RoyalIcon.PALETTE, "الإعدادات"),
    OwnerNavigationEntry(AdminSection.STORE_STATUS, "حالة استقبال الطلبات", RoyalIcon.ORDERS, "إدارة المتجر"),
    OwnerNavigationEntry(AdminSection.ROYAL_TV_CONTROL, "تحكم ROYAL TV", RoyalIcon.TV, "ROYAL TV"),
    OwnerNavigationEntry(AdminSection.ROYAL_TV_DEVICES, "أجهزة ROYAL TV", RoyalIcon.STORE, "ROYAL TV")
)

@Composable
fun AdminSidebar(
    section: AdminSection,
    onSectionSelected: (AdminSection) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(OwnerCard)
            .padding(horizontal = 10.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Royal3DAnimatedLogo(size = 42.dp)
            Spacer(Modifier.width(9.dp))
            Column {
                Text("الملكي", color = OwnerGreen, fontSize = 21.sp)
                Text("مركز إدارة المتجر", color = OwnerInk.copy(alpha = .72f), fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            val groups = ownerNavigationEntries.groupBy { it.group }
            groups.forEach { (group, entries) ->
                item(key = "group_$group") {
                    Text(
                        group,
                        color = OwnerGreen.copy(alpha = .78f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 10.dp, top = 12.dp, bottom = 3.dp)
                    )
                }
                items(entries.size, key = { entries[it].section.name }) { index ->
                    val entry = entries[index]
                    AdminMenuItem(entry.icon, entry.title, section == entry.section) {
                        onSectionSelected(entry.section)
                    }
                }
            }
        }
        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = OwnerGreen)
        ) {
            RoyalIconButton(
                icon = RoyalIcon.LOGOUT,
                contentDescription = "تسجيل الخروج",
                size = 22.dp,
                onClick = {},
                interactive = false,
                tint = OwnerGreen
            )
            Spacer(Modifier.width(8.dp))
            Text("تسجيل الخروج")
        }
    }
}

@Composable
fun AdminMenuItem(
    icon: RoyalIcon,
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val focused = remember { mutableStateOf(false) }
    val container = if (selected) OwnerGreen.copy(alpha = .16f) else Color.Transparent
    val borderColor = when {
        focused.value -> OwnerGreen
        selected -> OwnerGreen.copy(alpha = .65f)
        else -> Color.Transparent
    }
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .onFocusChanged { focused.value = it.isFocused },
        color = container,
        contentColor = OwnerInk,
        shape = RoundedCornerShape(13.dp),
        border = androidx.compose.foundation.BorderStroke(
            if (focused.value || selected) 1.dp else 0.dp,
            borderColor
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (selected) OwnerGreen else OwnerGreen.copy(alpha = .10f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    RoyalIconButton(
                        icon = icon,
                        contentDescription = title,
                        size = 27.dp,
                        onClick = {},
                        interactive = false,
                        tint = if (selected) OwnerInk else OwnerGreen
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                title,
                color = if (selected) OwnerGreen else OwnerInk,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Surface(
                    color = OwnerGreen,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.size(6.dp)
                ) {}
            }
        }
    }
}

@Composable
fun AdminTopBar(
    title: String,
    menuOpen: Boolean,
    onMenuClick: () -> Unit,
    onLogout: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(OwnerCard)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        RoyalIconButton(
            icon = if (menuOpen) RoyalIcon.CLOSE else RoyalIcon.MENU,
            contentDescription = if (menuOpen) "إغلاق القائمة" else "فتح القائمة",
            size = 30.dp,
            onClick = onMenuClick,
            tint = OwnerGreen
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = OwnerGreen, fontSize = 18.sp)
            Text("مساحة إدارة متجرك", color = OwnerInk.copy(alpha = .65f), fontSize = 10.sp)
        }
        RoyalDateTime(
            language = "ar",
            style = androidx.compose.ui.text.TextStyle(color = OwnerGreen, fontSize = 10.sp)
        )
        TextButton(onClick = onLogout) {
            RoyalIconButton(
                icon = RoyalIcon.LOGOUT,
                contentDescription = "خروج",
                size = 19.dp,
                onClick = {},
                interactive = false,
                tint = OwnerGreen
            )
        }
    }
}

@Composable
fun AdminHorizontalMenu(
    onlySections: Set<AdminSection>? = null,
    section: AdminSection,
    onSectionSelected: (AdminSection) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth()
            .background(OwnerCard)
            .heightIn(max = 270.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(ownerNavigationEntries.filter { onlySections == null || it.section in onlySections }, key = { it.section.name }) { entry ->
            val selected = section == entry.section
            Surface(
                onClick = { onSectionSelected(entry.section) },
                color = if (selected) OwnerGreen.copy(alpha = .14f) else OwnerCard,
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (selected) OwnerGreen else OwnerGreen.copy(alpha = .18f)
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoyalIconButton(
                        icon = entry.icon,
                        contentDescription = entry.title,
                        size = 32.dp,
                        onClick = {},
                        interactive = false,
                        tint = OwnerGreen
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        entry.title,
                        color = if (selected) OwnerGreen else OwnerInk,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
