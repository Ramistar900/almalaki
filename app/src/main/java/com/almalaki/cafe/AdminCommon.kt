package com.almalaki.cafe

import androidx.compose.ui.graphics.Color

const val ADMIN_SUPABASE_URL =
    "https://duvxxskgdmgrtaleedqu.supabase.co"

const val ADMIN_SUPABASE_KEY =
    "sb_publishable_L-BfALjb0TkdTlyLTWbFIg_aez3fjQd"

val AdminGold = Color(0xFFD4AF37)
val AdminBlack = Color(0xFF050505)
val AdminCream = Color(0xFFF5F0E5)
val AdminPanel = Color(0xFF111111)

// ألوان الواجهة الفاتحة للمالك وأقسام الإدارة
val OwnerGreen = Color(0xFF13805F)
val OwnerInk = Color(0xFF1F2A24)
val OwnerCard = Color(0xFFFFFFFF)

enum class AdminSection {
    HOME,
    CUSTOMERS,
    PRODUCTS,
    ORDERS,
    RESERVATIONS,
    ARCHIVE,
    ACCOUNT_SETTINGS,
    SALES,
    TOP_PRODUCTS,
    INTERFACE_SETTINGS,
    STORE_STATUS,
    TV_SETTINGS,
    ROYAL_TV,
    ROYAL_TV_CONTROL,
    ROYAL_TV_IDENTITY,
    ROYAL_TV_DEVICES
}
