package com.almalaki.cafe

import androidx.compose.ui.graphics.Color
import com.almalaki.cafe.royaltv.RoyalTVControlScreen
import com.almalaki.cafe.royaltv.identity.RoyalTVIdentitySettingsScreen
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AdminContent(
    section: AdminSection,
    onOpenSection: (AdminSection) -> Unit = {},
    onCopyJoinCode: () -> Unit = {},
    products: List<Product>,
    orders: List<AdminOrder>,
    archivedOrders: List<AdminArchivedOrder>,
    salesStats: AdminSalesStats,
    topProducts: List<AdminTopProduct>,
    loadingDashboard: Boolean,
    loadingArchive: Boolean,
    accountEmail: String,
    loadingAccount: Boolean,
    isDeveloperAccount: Boolean? = null,
    onRefreshAccount: () -> Unit,
    onChangeEmail: (String) -> Unit,
    onChangePassword: (String, String, String) -> Unit,
    message: String,
    name: String,
    category: String,
    price: String,
    galleryItems: List<String>,
    editingProductId: Int?,
    productDraft: ProductDraft,
    storeOpen: Boolean = true,
    onToggleStore: (Boolean) -> Unit = {},
    newOrdersCount: Int = 0,
    customerOrders: List<AdminOrder> = emptyList(),
    hiddenCategories: Set<String> = emptySet(),
    onToggleCategory: (String, Boolean) -> Unit = { _, _ -> },
    showBadges: Boolean = true,
    onToggleBadges: (Boolean) -> Unit = {},
    loading: Boolean,
    accessToken: String,
    context: android.content.Context,
    restaurantId: String,
    restaurantName: String,
    restaurantJoinCode: String,
    onShowRestaurantCode: () -> Unit,
    onNameChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: (Int) -> Unit = {},
    storeCurrencyCode: String = "SYP",
    onStoreCurrencyChange: (String) -> Unit = {},
    onEditProduct: (Product) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onSaveProduct: () -> Unit,
    onCancelEdit: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshArchive: () -> Unit,
    onOrderStatus: (Long, String) -> Unit,
    onDeleteOrder: (Long) -> Unit,
    highlightedOrderId: Long? = null
) {
        if (section == AdminSection.TV_SETTINGS) {
    CompositionLocalProvider(LocalRoyalAppearanceSettings provides loadRoyalAppearanceSettings(context, restaurantId), LocalContentColor provides OwnerInk) {
        AdminTVSettingsScreen(
            modifier = Modifier.fillMaxSize()
        )
    }
    return
}

if (section == AdminSection.ROYAL_TV) {
    RoyalTVScreen(
        modifier = Modifier.fillMaxSize()
    )
    return
}
if (section == AdminSection.ROYAL_TV_CONTROL) {
    CompositionLocalProvider(LocalRoyalAppearanceSettings provides loadRoyalAppearanceSettings(context, restaurantId), LocalContentColor provides OwnerInk) {
        RoyalTVControlScreen(
            modifier = Modifier.fillMaxSize()
        )
    }
    return
}
if (section == AdminSection.ROYAL_TV_DEVICES) {
    CompositionLocalProvider(LocalRoyalAppearanceSettings provides loadRoyalAppearanceSettings(context, restaurantId), LocalContentColor provides OwnerInk) {
        OwnerRoyalTVDevicesScreen(
            accessToken = accessToken,
            restaurantId = restaurantId,
            restaurantName = restaurantName,
            modifier = Modifier.fillMaxSize()
        )
    }
    return
}
    CompositionLocalProvider(LocalRoyalAppearanceSettings provides loadRoyalAppearanceSettings(context, restaurantId), LocalContentColor provides OwnerInk) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OwnerIvory)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (section == AdminSection.ACCOUNT_SETTINGS && message.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = OwnerCard
                    )
                ) {
                    Text(
                        text = message,
                        color = OwnerGreen,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        when (section) {
            AdminSection.HOME -> {
                item {
                    OwnerHomeDesign(
                        restaurantName = restaurantName,
                        ownerName = accountEmail,
                        joinCode = restaurantJoinCode,
                        salesStats = salesStats,
                        products = products,
                        onOpenSection = onOpenSection,
                        onAddProduct = { onOpenSection(AdminSection.PRODUCTS) },
                        onShowRestaurantCode = onShowRestaurantCode,
                        onCopyCode = onCopyJoinCode,
                        storeOpen = storeOpen,
                        onToggleStore = onToggleStore,
                        newOrdersCount = newOrdersCount,
                        hiddenCategories = hiddenCategories,
                        onToggleCategory = onToggleCategory,
                        showBadges = showBadges,
                        onToggleBadges = onToggleBadges
                    )
                }
            }

            AdminSection.PRODUCTS -> {
                item {
                    OwnerProductEditorDesign(
                        restaurantName = restaurantName,
                        name = name,
                        category = category,
                        price = price,
                        galleryItems = galleryItems,
                        editingProduct = products.firstOrNull { it.id == editingProductId },
                        categories = products.map { it.category.trim() }.filter { it.isNotEmpty() }.distinct(),
                        loading = loading,
                        draft = productDraft,
                        onNameChange = onNameChange,
                        onCategoryChange = onCategoryChange,
                        onPriceChange = onPriceChange,
                        onPickImage = onPickImage,
                        onRemoveImage = onRemoveImage,
                        storeCurrencyCode = storeCurrencyCode,
                        onStoreCurrencyChange = onStoreCurrencyChange,
                        onSaveProduct = onSaveProduct,
                        onCancelEdit = onCancelEdit,
                        onDeleteProduct = {
                            products.firstOrNull { it.id == editingProductId }?.let(onDeleteProduct)
                        }
                    )
                }
                item { SectionTitle("المنتجات الحالية") }
                items(
                    products,
                    key = { it.id }
                ) { product ->
                    ProductRow(
                        product = product,
                        currency = RoyalCurrencyManager.fromCode(storeCurrencyCode),
                        onEdit = { onEditProduct(product) },
                        onDelete = { onDeleteProduct(product) }
                    )
                }
            }

            AdminSection.RESERVATIONS -> {
                item {
                    OwnerReservationsSection(
                        accessToken = accessToken,
                        restaurantId = restaurantId,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            AdminSection.ORDERS -> {
                item { SectionTitle("الطلبات") }
                if (orders.isEmpty()) {
                    item {
                        Text(
                            text = "لا توجد طلبات حاليًا.",
                            color = OwnerInk
                        )
                    }
                } else {
                    items(
                        orders,
                        key = { it.id }
                    ) { order ->
                        AdminOrderCard(
    order = order,
    accessToken = accessToken,
    restaurantId = restaurantId,
    restaurantName = restaurantName,
    onStatus = onOrderStatus,
    onDelete = onDeleteOrder,
    openDetails = order.id == highlightedOrderId
)
                    }
                }
            }

            AdminSection.ARCHIVE -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الأرشيف 📦",
                            color = OwnerGreen,
                            fontSize = 24.sp,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onRefreshArchive,
                            enabled = !loadingArchive
                        ) {
                            Text(
                                if (loadingArchive) "جاري..."
                                else "تحديث"
                            )
                        }
                    }
                }

                if (archivedOrders.isEmpty()) {
                    item {
                        Text(
                            text = if (loadingArchive) {
                                "جاري تحميل الأرشيف..."
                            } else {
                                "لا توجد طلبات مؤرشفة."
                            },
                            color = OwnerInk
                        )
                    }
                } else {
                    items(
                        archivedOrders,
                        key = { it.archiveId }
                    ) { order ->
                        ArchivedOrderCard(order)
                    }
                }
            }

            AdminSection.ACCOUNT_SETTINGS -> {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = OwnerCard)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("نوع الحساب", color = OwnerInk, fontSize = 14.sp)
                            Text(
                                text = when (isDeveloperAccount) {
                                    true -> "المطور الملكي 🔐"
                                    false -> "حساب مالك متجر 👑"
                                    null -> "جارٍ التحقق من نوع الحساب..."
                                },
                                color = OwnerGreen,
                                fontSize = 20.sp
                            )
                            Text(
                                text = if (isDeveloperAccount == true) {
                                    "تم التحقق من صلاحية المطوّر مباشرةً من الخادم."
                                } else if (isDeveloperAccount == false) {
                                    "هذا الحساب يملك صلاحيات إدارة متجره فقط."
                                } else {
                                    "لا يتم تحديد الصلاحيات من بيانات محفوظة داخل التطبيق."
                                },
                                color = OwnerInk,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                item {
                    AccountSettingsScreen(
                        currentEmail = accountEmail,
                        loading = loadingAccount,
                        onRefresh = onRefreshAccount,
                        onChangeEmail = onChangeEmail,
                        onChangePassword = onChangePassword
                    )
                    if (restaurantId.isNotBlank() && isDeveloperAccount != true) {
                        OwnerWhatsAppSettings(
                            accessToken = accessToken,
                            restaurantId = restaurantId
                        )
                    }
                }
            }
            
AdminSection.INTERFACE_SETTINGS -> {
    item {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = OwnerCard)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("رمز ربط الزبائن", color = OwnerGreen, fontSize = 18.sp)
                    Text(restaurantName, color = OwnerInk)
                    Text("هذا هو الرمز المخصص للزبائن فقط، ويبدأ بـ ROYAL- ويتبعه 12 خانة. انسخه أو شارك QR ليُدخله الزبون في شاشة «يرجى الربط». لا تستخدم رمز ROYAL-STORE الخاص بترخيص التلفاز.", color = OwnerInk, fontSize = 12.sp)
                    Button(
                        onClick = onShowRestaurantCode,
                        enabled = restaurantJoinCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = OwnerGreen, contentColor = Color.White)
                    ) {
                        Text("عرض رمز ربط الزبائن وQR")
                    }
                    if (restaurantJoinCode.isBlank()) {
                        Text("رمز ربط الزبائن غير متاح حالياً؛ لم يتم عرض رمز ترخيص التلفاز كبديل.", color = OwnerGreen, fontSize = 12.sp)
                    }
                }
            }

            if (restaurantId.isNotBlank()) {
                AdminInterfaceSettings(
                    context = context,
                    accessToken = accessToken,
                    restaurantId = restaurantId,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = "تعذر تحميل هوية المتجر؛ لم يتم فتح إعدادات الهوية لتجنب حفظها في نطاق خاطئ.",
                    color = OwnerGreen
                )
            }

            HorizontalDivider()

            AdminCustomerSections(
                accessToken = accessToken,
                restaurantId = restaurantId,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

            
            AdminSection.STORE_STATUS -> {
                item {
                    OwnerStoreStatusScreen(
                        accessToken = accessToken,
                        restaurantId = restaurantId,
                        restaurantName = restaurantName,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            AdminSection.TV_SETTINGS -> Unit

            AdminSection.ROYAL_TV -> {
    item {
        RoyalTVScreen(
            modifier = Modifier.fillMaxWidth()
        )
    }
}

AdminSection.ROYAL_TV_CONTROL -> {
    item {
        RoyalTVControlScreen(
            modifier = Modifier.fillMaxWidth()
        )
    }
}

AdminSection.ROYAL_TV_IDENTITY -> {
    item {
        RoyalTVIdentitySettingsScreen(
            modifier = Modifier.fillMaxWidth(),
            context = context
        )
    }
}

AdminSection.ROYAL_TV_DEVICES -> Unit
            
AdminSection.SALES -> {
    item {
        RoyalSalesRecordsScreen(
            accessToken = accessToken,
            restaurantId = restaurantId,
            modifier = Modifier
                .fillMaxWidth()
                .height(600.dp)
        )
    }
}

            AdminSection.CUSTOMERS -> {
                item {
                    OwnerCustomersPanel(orders = customerOrders)
                }
            }
            AdminSection.TOP_PRODUCTS -> {
                item {
                    DashboardHeader(
                        loading = loadingDashboard,
                        onRefresh = onRefresh
                    )
                }
                item { SectionTitle("الأكثر طلبًا 🔥") }
                if (topProducts.isEmpty()) {
                    item {
                        Text(
                            text = "لا توجد مبيعات مكتملة لعرض الترتيب بعد.",
                            color = OwnerInk
                        )
                    }
                } else {
                    items(
                        topProducts,
                        key = { it.productId }
                    ) { product ->
                        TopProductRow(product)
                    }
                }
            }
        }
    }
    }
}

@Composable
fun DashboardHeader(
    loading: Boolean,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "لوحة المالك 👑",
                color = OwnerGreen,
                fontSize = 25.sp
            )
            Text(
                text = "ملخص نشاط الكافيه",
                color = OwnerInk,
                fontSize = 14.sp
            )
        }
        OutlinedButton(
            onClick = onRefresh,
            enabled = !loading
        ) {
            Text(if (loading) "جاري..." else "تحديث")
        }
    }
}

@Composable
fun SalesCards(stats: AdminSalesStats) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ملخص الإيرادات", color = OwnerInk, fontSize = 14.sp)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            SalesCard("اليوم", stats.today, RoyalIcon.SALES)
            SalesCard("هذا الأسبوع", stats.week, RoyalIcon.TOP_PRODUCTS)
            SalesCard("هذا الشهر", stats.month, RoyalIcon.ARCHIVE)
        }
    }
}

@Composable
fun SalesCard(title: String, amount: Double, icon: RoyalIcon) {
    Card(
        modifier = Modifier.width(184.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = OwnerCard)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoyalIconButton(
                    icon = icon,
                    contentDescription = title,
                    size = 28.dp,
                    onClick = {},
                    interactive = false,
                    tint = OwnerGreen
                )
                Spacer(Modifier.width(7.dp))
                Text(title, color = OwnerInk.copy(alpha = .78f), fontSize = 12.sp)
            }
            Text(
                text = formatPrice(amount),
                color = OwnerGreen,
                fontSize = 21.sp
            )
        }
    }
}

@Composable
fun QuickStats(
    ordersCount: Int,
    productsCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        SmallStat("الطلبات", ordersCount.toString(), RoyalIcon.ORDERS, Modifier.weight(1f))
        SmallStat("المنتجات", productsCount.toString(), RoyalIcon.PRODUCTS, Modifier.weight(1f))
    }
}

@Composable
fun SmallStat(
    title: String,
    value: String,
    icon: RoyalIcon,
    modifier: Modifier
) {
    Card(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = OwnerCard)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoyalIconButton(
                icon = icon,
                contentDescription = title,
                size = 32.dp,
                onClick = {},
                interactive = false,
                tint = OwnerGreen
            )
            Spacer(Modifier.width(9.dp))
            Column {
                Text(text = title, color = OwnerInk.copy(alpha = .72f), fontSize = 11.sp)
                Text(text = value, color = OwnerGreen, fontSize = 22.sp)
            }
        }
    }
}

@Composable
fun SalesInfo(
    todayOrders: Int,
    weekOrders: Int,
    monthOrders: Int
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("طلبات اليوم: $todayOrders", color = OwnerInk)
        Text("طلبات هذا الأسبوع: $weekOrders", color = OwnerInk)
        Text("طلبات هذا الشهر: $monthOrders", color = OwnerInk)
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        text = title,
        color = OwnerGreen,
        fontSize = 22.sp,
        modifier = Modifier.padding(vertical = 6.dp)
    )
}
