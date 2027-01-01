package com.almalaki.cafe

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import com.royal.adaptive.LocalRoyalAdaptiveProfile

import android.content.res.Configuration
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class AdminOrder(
val id: Long,
val orderNumber: String,
val customerName: String,
val customerPhone: String,
val deliveryAddress: String,
val fulfillmentType: String,
val totalAmount: Double,
val status: String,
val createdAt: String = ""
)

data class AdminOrderItem(
val id: Long,
val orderId: Long,
val productId: Int,
val productName: String,
val quantity: Int,
val unitPrice: Double,
val subtotal: Double
)

data class AdminSalesStats(
val today: Double = 0.0,
val week: Double = 0.0,
val month: Double = 0.0,
val todayOrders: Int = 0,
val weekOrders: Int = 0,
val monthOrders: Int = 0
)

data class AdminTopProduct(
val productId: Int,
val name: String,
val quantity: Int,
val revenue: Double
)

@Composable
fun AdminScreen(
    accessToken: String,
    onLogout: () -> Unit,
    onBack: () -> Unit
) {
val context = LocalContext.current
val configuration = LocalConfiguration.current
val adaptiveProfile = LocalRoyalAdaptiveProfile.current
val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
val useWideAdminLayout = isLandscape &&
    (adaptiveProfile.isTelevision || adaptiveProfile.windowWidthDp >= 840.dp)
    var ownerRestaurantId by remember { mutableStateOf("") }
    var ownerRestaurants by remember { mutableStateOf<List<OwnerRestaurant>>(emptyList()) }
    var ownerSessionToken by remember { mutableStateOf(accessToken) }
    var restaurantMenuExpanded by remember { mutableStateOf(false) }
    var isDeveloperAccount by remember { mutableStateOf<Boolean?>(null) }
    var showRestaurantCodeDialog by remember { mutableStateOf(false) }
    var interfaceSettings by remember {
        mutableStateOf(RoyalInterfaceSettings())
    }

var section by remember { mutableStateOf(AdminSection.HOME) }
var menuOpen by remember { mutableStateOf(false) }
var moreOpen by remember { mutableStateOf(false) }
val sectionHistory = remember { mutableStateListOf<AdminSection>() }
BackHandler {
    if (menuOpen) {
        menuOpen = false
    } else if (sectionHistory.isNotEmpty()) {
        section = sectionHistory.removeAt(sectionHistory.lastIndex)
    } else if (section != AdminSection.HOME) {
        section = AdminSection.HOME
    } else {
        onBack()
    }
}

var name by remember { mutableStateOf("") }
var category by remember { mutableStateOf("") }
var price by remember { mutableStateOf("") }
var galleryItems by remember { mutableStateOf<List<String>>(emptyList()) }
var editingProductId by remember { mutableStateOf<Int?>(null) }
val productDraft = remember { ProductDraft() }
var message by remember { mutableStateOf("") }

LaunchedEffect(accessToken) {
    if (ownerSessionToken != accessToken) {
        // Never carry a previous account's tenant into a newly authenticated session.
        ownerRestaurantId = ""
        ownerRestaurants = emptyList()
        ownerSessionToken = accessToken
    }
    isDeveloperAccount = try {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            isRoyalDeveloperAccount(accessToken)
        }
    } catch (_: Exception) {
        null
    }

    if (isDeveloperAccount == true) {
        ownerRestaurants = emptyList()
        ownerRestaurantId = ""
        return@LaunchedEffect
    }

    try {
        val loadedRestaurants = kotlinx.coroutines.withContext(
            kotlinx.coroutines.Dispatchers.IO
        ) {
            registerAlmalakiLicenseDevice(context, accessToken)
            loadOwnerRestaurants(accessToken)
        }
        ownerRestaurants = loadedRestaurants
        if (loadedRestaurants.isEmpty()) {
            ownerRestaurantId = ""
            message = "لا توجد متاجر مرتبطة بهذا الحساب. استخدم رمز تفعيل المالك أولاً."
            return@LaunchedEffect
        }
        if (ownerRestaurantId !in loadedRestaurants.map { it.id }) {
            ownerRestaurantId = loadedRestaurants.first().id
        }
    } catch (error: Exception) {
        // A transient code/read failure must not erase the selected tenant ID.
        // Keep the tenant selection intact; scoped queries will fail closed until recovery.
        message = error.message ?: "تعذر تحميل المطاعم المرتبطة بحساب المالك."
    }
}
var loading by remember { mutableStateOf(false) }

var products by remember { mutableStateOf<List<Product>>(emptyList()) }
var orders by remember { mutableStateOf<List<AdminOrder>>(emptyList()) }
var archivedOrders by remember { mutableStateOf<List<AdminArchivedOrder>>(emptyList()) }
var salesStats by remember { mutableStateOf(AdminSalesStats()) }
var topProducts by remember { mutableStateOf<List<AdminTopProduct>>(emptyList()) }
var loadingDashboard by remember { mutableStateOf(false) }
var loadingArchive by remember { mutableStateOf(false) }
var accountEmail by remember { mutableStateOf("") }
var loadingAccount by remember { mutableStateOf(false) }
var orderAlertVisible by remember { mutableStateOf(false) }
var highlightedOrderId by remember { mutableStateOf<Long?>(null) }
var orderAlertMessage by remember { mutableStateOf("🔔 يوجد طلب جديد") }
var orderAlertInitialized by remember { mutableStateOf(false) }
var lastKnownOrderIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
LaunchedEffect(message) {
    if (message.isNotEmpty()) {
        kotlinx.coroutines.delay(4000)
        message = ""
    }
}

val imagePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(5)
) { uris ->
    if (uris.isNotEmpty()) {
        galleryItems = (galleryItems + uris.map { it.toString() }).take(5)
        message = "تم اختيار ${galleryItems.size} صورة ✅"
    }
}

fun refreshProducts() {
    val requestedRestaurantId = ownerRestaurantId
    if (requestedRestaurantId.isBlank()) return

    Thread {
        try {
            val loadedProducts = loadProducts(accessToken, requestedRestaurantId)
            Handler(Looper.getMainLooper()).post {
                if (ownerRestaurantId == requestedRestaurantId) {
                    products = loadedProducts
                }
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post {
                if (ownerRestaurantId == requestedRestaurantId) {
                    message = e.message ?: "تعذر تحميل المنتجات."
                }
            }
        }
    }.start()
}

fun refreshOrders() {
    val requestedRestaurantId = ownerRestaurantId
    if (requestedRestaurantId.isBlank()) return

    Thread {
        try {
            val loadedOrders = loadAdminOrders(accessToken, requestedRestaurantId)
            Handler(Looper.getMainLooper()).post {
                if (ownerRestaurantId == requestedRestaurantId) {
                    orders = loadedOrders
                }
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post {
                if (ownerRestaurantId == requestedRestaurantId) {
                    message = e.message ?: "تعذر تحميل الطلبات."
                }
            }
        }
    }.start()
}

fun refreshArchive() {
    val requestedRestaurantId = ownerRestaurantId
    if (requestedRestaurantId.isBlank()) return
    loadingArchive = true

    Thread {
        try {
            val loadedArchive = loadArchivedOrders(accessToken, requestedRestaurantId)
            Handler(Looper.getMainLooper()).post {
                if (ownerRestaurantId == requestedRestaurantId) {
                    archivedOrders = loadedArchive
                    loadingArchive = false
                }
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post {
                if (ownerRestaurantId == requestedRestaurantId) {
                    message = e.message ?: "تعذر تحميل الأرشيف."
                    loadingArchive = false
                }
            }
        }
    }.start()
}

fun refreshAccount() {
    loadingAccount = true
    Thread {
        try {
            val email = loadCurrentAccountEmail(accessToken)
            Handler(Looper.getMainLooper()).post { accountEmail = email }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { message = e.message ?: "تعذر تحميل بيانات الحساب." }
        } finally {
            Handler(Looper.getMainLooper()).post { loadingAccount = false }
        }
    }.start()
}

fun changeEmail(newEmail: String) {
    loadingAccount = true
    Thread {
        try {
            updateAccountEmail(accessToken, newEmail)
            Handler(Looper.getMainLooper()).post {
                accountEmail = newEmail.trim()
                message = "تم تغيير البريد الإلكتروني بنجاح ✓"
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { message = e.message ?: "تعذر تغيير البريد الإلكتروني." }
        } finally {
            Handler(Looper.getMainLooper()).post { loadingAccount = false }
        }
    }.start()
}

fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
    loadingAccount = true
    Thread {
        try {
            updateAccountPassword(accessToken, currentPassword, newPassword, confirmPassword)
            Handler(Looper.getMainLooper()).post {
                AppSounds.passwordChanged(context)
                message = "تم تغيير كلمة المرور بنجاح ✓"
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { message = e.message ?: "تعذر تغيير كلمة المرور." }
        } finally {
            Handler(Looper.getMainLooper()).post { loadingAccount = false }
        }
    }.start()
}

fun refreshDashboard() {
    val requestedRestaurantId = ownerRestaurantId
    if (requestedRestaurantId.isBlank()) return
    loadingDashboard = true

    Thread {
        try {
            val currentProducts = loadProducts(accessToken, requestedRestaurantId)
            val currentOrders = loadAdminOrders(accessToken, requestedRestaurantId)
            val completedOrders = currentOrders.filter { it.status.equals("completed", ignoreCase = true) }
            val currentSalesStats = calculateSalesStats(accessToken, requestedRestaurantId)
            val currentTopProducts = calculateTopProducts(
                accessToken,
                completedOrders,
                currentProducts,
                requestedRestaurantId
            )
            Handler(Looper.getMainLooper()).post {
                if (ownerRestaurantId == requestedRestaurantId) {
                    products = currentProducts
                    orders = currentOrders
                    salesStats = currentSalesStats
                    topProducts = currentTopProducts
                }
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post {
                if (ownerRestaurantId == requestedRestaurantId) {
                    message = e.message ?: "تعذر تحديث لوحة التحكم."
                }
            }
        } finally {
            Handler(Looper.getMainLooper()).post {
                if (ownerRestaurantId == requestedRestaurantId) {
                    loadingDashboard = false
                }
            }
        }
    }.start()
}
LaunchedEffect(Unit) {
    refreshAccount()
}
LaunchedEffect(ownerRestaurantId) {
    if (ownerRestaurantId.isBlank()) return@LaunchedEffect
    stopRoyalOrderAlert()
    orderAlertVisible = false
    highlightedOrderId = null
    orderAlertMessage = "🔔 يوجد طلب جديد"
    migrateLegacyRoyalInterfaceSettings(context, ownerRestaurantId)
    RoyalTextLogoSettings.migrateLegacy(context, ownerRestaurantId)
    interfaceSettings = loadRoyalInterfaceSettings(context, ownerRestaurantId)
    loading = false
    loadingDashboard = false
    loadingArchive = false
    products = emptyList()
    orders = emptyList()
    archivedOrders = emptyList()
    salesStats = AdminSalesStats()
    topProducts = emptyList()
    editingProductId = null
    name = ""
    category = ""
    price = ""
    galleryItems = emptyList()
    refreshDashboard()
    refreshArchive()
}

LaunchedEffect(accessToken, ownerRestaurantId) {
    if (ownerRestaurantId.isBlank()) return@LaunchedEffect
    orderAlertInitialized = false
    lastKnownOrderIds = emptySet()
    while (true) {
        try {
            val currentOrders = kotlinx.coroutines.withContext(
    kotlinx.coroutines.Dispatchers.IO
) {
    loadAdminOrders(accessToken, ownerRestaurantId)
            }

            val currentIds = currentOrders.map { it.id }.toSet()

            if (!orderAlertInitialized) {
                lastKnownOrderIds = currentIds
                orderAlertInitialized = true
            } else {
                val newOrders = currentOrders.filter { order ->
                    order.id !in lastKnownOrderIds &&
                        order.status.equals("new", ignoreCase = true)
                }

                if (newOrders.isNotEmpty()) {
    val alertOrder = newOrders.first()

    val alertItems = kotlinx.coroutines.withContext(
        kotlinx.coroutines.Dispatchers.IO
    ) {
        loadOrderItems(
            accessToken = accessToken,
            orderId = alertOrder.id,
            restaurantId = ownerRestaurantId
        )
    }

    val isDelivery =
        alertOrder.fulfillmentType.contains("توصيل", ignoreCase = true)

    val itemsText = alertItems.joinToString("\n") { item ->
        "${item.productName} × ${item.quantity}"
    }

    orderAlertMessage = buildString {
        appendLine(
            if (isDelivery) {
                "🔔 طلب توصيل جديد"
            } else {
                "🔔 طلب جديد"
            }
        )

        appendLine(alertOrder.customerName)

        if (itemsText.isNotBlank()) {
            appendLine(itemsText)
        }

        if (isDelivery && alertOrder.deliveryAddress.isNotBlank()) {
            appendLine("🚚 ملاحظة توصيل:")
            appendLine(alertOrder.deliveryAddress)
        }

        append("💰 المجموع: ${alertOrder.totalAmount} ل.س")
        
    }

    highlightedOrderId = alertOrder.id
    orderAlertVisible = true
    startRoyalOrderAlert(context)
                }
                                lastKnownOrderIds = currentIds
            }

            orders = currentOrders

        } catch (e: Exception) {
            message = e.message ?: "تعذر فحص الطلبات الجديدة."
        }

        kotlinx.coroutines.delay(5000L)
    }
}
DisposableEffect(accessToken, ownerRestaurantId) {
    if (ownerRestaurantId.isNotBlank()) {
        startRoyalOrderRealtime(
            accessToken = accessToken,
            restaurantId = ownerRestaurantId,
            context = context
        ) {
            orderAlertVisible = true
            startRoyalOrderAlert(context)
        }
    }

    onDispose {
        stopRoyalOrderRealtime()
    }
}
fun openSection(target: AdminSection) {
    if (target != section) {
        sectionHistory.add(section)
    }

    section = target
    menuOpen = false
    when (target) {
        AdminSection.HOME, AdminSection.SALES, AdminSection.TOP_PRODUCTS -> refreshDashboard()
        AdminSection.PRODUCTS -> refreshProducts()
        AdminSection.ORDERS -> refreshOrders()
        AdminSection.CUSTOMERS -> refreshOrders()
        AdminSection.RESERVATIONS -> Unit
        AdminSection.ARCHIVE -> refreshArchive()
        AdminSection.ACCOUNT_SETTINGS -> refreshAccount()
        AdminSection.INTERFACE_SETTINGS -> Unit
        AdminSection.STORE_STATUS -> Unit
        AdminSection.TV_SETTINGS -> Unit
        AdminSection.ROYAL_TV -> Unit
        AdminSection.ROYAL_TV_CONTROL -> Unit
        AdminSection.ROYAL_TV_IDENTITY -> Unit
        AdminSection.ROYAL_TV_DEVICES -> Unit
    }
}
if (isDeveloperAccount == true) {
    DeveloperAdminScreen(
        accessToken = accessToken,
        onLogout = onLogout
    )
    return
}

if (section == AdminSection.ROYAL_TV) {
    RoyalTVScreen(
        modifier = Modifier.fillMaxSize()
    )
    return
}

Column(
    modifier = Modifier
        .fillMaxSize()
        .background(OwnerIvory)
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Royal3DAnimatedLogo(size = 38.dp, restaurantId = ownerRestaurantId)

        if (isDeveloperAccount != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isDeveloperAccount == true) "المطور الملكي" else "مالك المتجر",
                color = OwnerShellInk,
                fontSize = 12.sp
            )
        }

        if (ownerRestaurants.size > 1) {
            Box {
                TextButton(onClick = { restaurantMenuExpanded = true }, colors = ButtonDefaults.textButtonColors(contentColor = OwnerShellInk)) {
                    Text(ownerRestaurants.firstOrNull { it.id == ownerRestaurantId }?.name ?: "اختر المتجر")
                    Text("⌄")
                }
                DropdownMenu(expanded = restaurantMenuExpanded, onDismissRequest = { restaurantMenuExpanded = false }) {
                    ownerRestaurants.forEach { restaurant ->
                        DropdownMenuItem(
                            text = { Text(restaurant.name) },
                            onClick = {
                                restaurantMenuExpanded = false
                                if (ownerRestaurantId != restaurant.id) {
                                    ownerRestaurantId = restaurant.id
                                    message = "تم اختيار المتجر"
                                }
                            }
                        )
                    }
                }
            }
        } else if (ownerRestaurants.isNotEmpty()) {
            Text(text = ownerRestaurants.first().name, color = OwnerShellInk, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.weight(1f))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(AdminBlack)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            RoyalShinyLogo(restaurantId = ownerRestaurantId)
        }
    }
    val selectedOwnerRestaurant = ownerRestaurants.firstOrNull { it.id == ownerRestaurantId }
    var appearanceTick by remember { mutableStateOf(0) }
    val ownerAppearance = remember(ownerRestaurantId, appearanceTick) { loadRoyalAppearanceSettings(context, ownerRestaurantId) }
    val setOwnerAppearance: ((RoyalAppearanceSettings) -> RoyalAppearanceSettings) -> Unit = { transform ->
        val requestedRestaurantId = ownerRestaurantId
        if (requestedRestaurantId.isNotBlank()) {
            val next = transform(loadRoyalAppearanceSettings(context, requestedRestaurantId))
            saveRoyalAppearanceSettings(context, requestedRestaurantId, next)
            appearanceTick++
            Thread {
                try {
                    val published = publishOwnerAppearance(context, accessToken, requestedRestaurantId, next)
                    Handler(Looper.getMainLooper()).post {
                        message = if (published) "تم تحديث الواجهة للزبائن" else "تم الحفظ محلياً، وتعذر إرسال التحديث للزبائن."
                    }
                } catch (e: Exception) {
                    Handler(Looper.getMainLooper()).post { message = e.message ?: "تعذر تحديث الواجهة للزبائن." }
                }
            }.start()
        }
    }
    val toggleStore: (Boolean) -> Unit = { value ->
        val requestedRestaurantId = ownerRestaurantId
        if (requestedRestaurantId.isNotBlank()) Thread {
            try {
                setStoreAcceptsOrders(accessToken, requestedRestaurantId, value)
                Handler(Looper.getMainLooper()).post {
                    ownerRestaurants = ownerRestaurants.map {
                        if (it.id == requestedRestaurantId) it.copy(acceptsOrders = value) else it
                    }
                    message = if (value) "المتجر مفتوح للطلبات" else "المتجر مغلق للطلبات"
                }
            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).post { message = e.message ?: "تعذر تغيير حالة المتجر." }
            }
        }.start()
    }
    if (selectedOwnerRestaurant != null && section in listOf(AdminSection.ROYAL_TV_CONTROL, AdminSection.ROYAL_TV_IDENTITY, AdminSection.ROYAL_TV_DEVICES)) {
        OwnerStoreLicenseCard(
            accessToken = accessToken,
            restaurantId = selectedOwnerRestaurant.id,
            restaurantName = selectedOwnerRestaurant.name
        )
    }
    if (showRestaurantCodeDialog && selectedOwnerRestaurant != null) {
        OwnerRestaurantCodeDialog(
            restaurantName = selectedOwnerRestaurant.name,
            joinCode = selectedOwnerRestaurant.joinCode,
            onDismiss = { showRestaurantCodeDialog = false }
        )
    }
    if (useWideAdminLayout) {
    Column(
    modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
) {

        if (orderAlertVisible) {
    RoyalOrderAlertBanner(
        visible = true,
        message = orderAlertMessage,
        onStop = {
            stopRoyalOrderAlert()
            orderAlertVisible = false
        },
        onOpen = {
            section = AdminSection.ORDERS
            stopRoyalOrderAlert()
            orderAlertVisible = false
        }
    )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AdminSidebar(section = section, onSectionSelected = ::openSection, onLogout = onLogout,
                modifier = Modifier.fillMaxHeight().width(220.dp))
            VerticalDivider(color = OwnerGreen.copy(alpha = 0.35f))
            AdminContent(
                section = section, products = products, orders = orders, archivedOrders = archivedOrders,
                loadingArchive = loadingArchive, salesStats = salesStats, topProducts = topProducts,
                loadingDashboard = loadingDashboard, accountEmail = accountEmail, loadingAccount = loadingAccount,
                onOpenSection = ::openSection,
                storeOpen = selectedOwnerRestaurant?.acceptsOrders ?: true,
                onToggleStore = toggleStore,
                newOrdersCount = orders.count { it.status == "new" },
                customerOrders = orders,
                hiddenCategories = ownerAppearance.hiddenCategories.toSet(),
                onToggleCategory = { category, visible ->
                    setOwnerAppearance { s -> s.copy(hiddenCategories = if (visible) s.hiddenCategories - category else (s.hiddenCategories + category).distinct()) }
                },
                showBadges = ownerAppearance.showBadges,
                onToggleBadges = { value -> setOwnerAppearance { s -> s.copy(showBadges = value) } },
                onCopyJoinCode = { copyJoinCodeToClipboard(context, ownerRestaurants.firstOrNull { it.id == ownerRestaurantId }?.joinCode.orEmpty()) },
                isDeveloperAccount = isDeveloperAccount,
                onRefreshAccount = ::refreshAccount, onChangeEmail = ::changeEmail, onChangePassword = ::changePassword,
                message = message, name = name, category = category, price = price,
                galleryItems = galleryItems, editingProductId = editingProductId, loading = loading, productDraft = productDraft,
                accessToken = accessToken, context = context, restaurantId = selectedOwnerRestaurant?.id.orEmpty(), restaurantName = selectedOwnerRestaurant?.name.orEmpty(), restaurantJoinCode = selectedOwnerRestaurant?.joinCode.orEmpty(), onShowRestaurantCode = { showRestaurantCodeDialog = true }, onNameChange = { name = it },
                onCategoryChange = { category = it }, onPriceChange = { price = it },
                onPickImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRemoveImage = { index -> galleryItems = galleryItems.filterIndexed { i, _ -> i != index } },
                storeCurrencyCode = ownerAppearance.baseCurrencyCode,
                onStoreCurrencyChange = { code -> setOwnerAppearance { s -> s.copy(baseCurrencyCode = code, currencyLabel = RoyalCurrencyManager.fromCode(code).symbol) } },
                onEditProduct = {
                    editingProductId = it.id; name = it.name; category = it.category; price = it.price.toString(); productDraft.loadFrom(it); galleryItems = it.imageUrls
                    galleryItems = emptyList(); message = "يمكنك تعديل بيانات المنتج الآن."; section = AdminSection.PRODUCTS
                },
                onDeleteProduct = { product ->
                    val requestedRestaurantId = ownerRestaurantId
                    if (requestedRestaurantId.isNotBlank()) Thread {
                        try {
                            deleteProduct(accessToken, product.id, requestedRestaurantId)
                            val loadedProducts = loadProducts(accessToken, requestedRestaurantId)
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    products = loadedProducts
                                    message = "تم حذف المنتج بنجاح ✅"
                                }
                            }
                        } catch (e: Exception) {
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    message = e.message ?: "تعذر حذف المنتج."
                                }
                            }
                        }
                    }.start()
                },
                onSaveProduct = {
                    val requestedRestaurantId = ownerRestaurantId
                    if (requestedRestaurantId.isNotBlank()) {
                        saveProduct(
                            context,
                            accessToken,
                            name,
                            category,
                            price,
                            galleryItems,
                            editingProductId,
                            requestedRestaurantId,
                            { value ->
                                Handler(Looper.getMainLooper()).post {
                                    if (ownerRestaurantId == requestedRestaurantId) loading = value
                                }
                            },
                            { value ->
                                Handler(Looper.getMainLooper()).post {
                                    if (ownerRestaurantId == requestedRestaurantId) message = value
                                }
                            },
                            { value ->
                                Handler(Looper.getMainLooper()).post {
                                    if (ownerRestaurantId == requestedRestaurantId) products = value
                                }
                            },
                            {
                                Handler(Looper.getMainLooper()).post {
                                    if (ownerRestaurantId == requestedRestaurantId) {
                                        name = ""
                                        category = ""
                                        price = ""
                                        galleryItems = emptyList()
                                        editingProductId = null
                                        productDraft.reset()
                                    }
                                }
                            },
                            productDraft.toExtras()
                        )
                    }
                },
                onCancelEdit = { editingProductId = null; name = ""; category = ""; price = ""; galleryItems = emptyList(); message = ""; productDraft.reset() },
                onRefresh = { refreshDashboard() }, onRefreshArchive = { refreshArchive() },
                onOrderStatus = { orderId, status ->
                    val requestedRestaurantId = ownerRestaurantId
                    if (requestedRestaurantId.isNotBlank()) Thread {
                        try {
                            updateOrderStatusAsync(accessToken, orderId, status, requestedRestaurantId)
                            val loadedOrders = loadAdminOrders(accessToken, requestedRestaurantId)
                            val loadedStats = calculateSalesStats(accessToken, requestedRestaurantId)
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    orders = loadedOrders
                                    salesStats = loadedStats
                                    message = "تم تحديث حالة الطلب ✅"
                                }
                            }
                        } catch (e: Exception) {
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    message = e.message ?: "تعذر تحديث حالة الطلب."
                                }
                            }
                        }
                    }.start()
                },
                onDeleteOrder = { orderId ->
                    val requestedRestaurantId = ownerRestaurantId
                    if (requestedRestaurantId.isNotBlank()) Thread {
                        try {
                            deleteCancelledOrder(accessToken, orderId, requestedRestaurantId)
                            val loadedOrders = loadAdminOrders(accessToken, requestedRestaurantId)
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    orders = loadedOrders
                                    message = "تم حذف الطلب الملغى ✅"
                                }
                            }
                        } catch (e: Exception) {
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    message = e.message ?: "تعذر حذف الطلب."
                                }
                            }
                        }
                    }.start()
                }
            )
                }

             if (section != AdminSection.ROYAL_TV) {
             RoyalBottomBar(newsText = interfaceSettings.newsText, restaurantId = ownerRestaurantId)
        }
    }
    } else {
        Column(
    modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
) {
            OwnerTopHeader(title = adminSectionTitle(section), subtitle = "مساحة إدارة متجرك",
                onMore = { menuOpen = !menuOpen }, onLogout = onLogout)
            if (menuOpen) AdminHorizontalMenu(section = section, onSectionSelected = ::openSection)
            if (moreOpen) AdminHorizontalMenu(section = section, onlySections = ownerMoreSections, onSectionSelected = { moreOpen = false; openSection(it) })
            if (orderAlertVisible) {
    RoyalOrderAlertBanner(
        visible = true,
        message = orderAlertMessage,
        onStop = {
            stopRoyalOrderAlert()
            orderAlertVisible = false
        },
        onOpen = {
            section = AdminSection.ORDERS
            stopRoyalOrderAlert()
            orderAlertVisible = false
        }
    )
            }
                        Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
            AdminContent(
                section = section, products = products, orders = orders, archivedOrders = archivedOrders,
                loadingArchive = loadingArchive, salesStats = salesStats, topProducts = topProducts,
                loadingDashboard = loadingDashboard, accountEmail = accountEmail, loadingAccount = loadingAccount,
                onOpenSection = ::openSection,
                storeOpen = selectedOwnerRestaurant?.acceptsOrders ?: true,
                onToggleStore = toggleStore,
                newOrdersCount = orders.count { it.status == "new" },
                customerOrders = orders,
                hiddenCategories = ownerAppearance.hiddenCategories.toSet(),
                onToggleCategory = { category, visible ->
                    setOwnerAppearance { s -> s.copy(hiddenCategories = if (visible) s.hiddenCategories - category else (s.hiddenCategories + category).distinct()) }
                },
                showBadges = ownerAppearance.showBadges,
                onToggleBadges = { value -> setOwnerAppearance { s -> s.copy(showBadges = value) } },
                onCopyJoinCode = { copyJoinCodeToClipboard(context, ownerRestaurants.firstOrNull { it.id == ownerRestaurantId }?.joinCode.orEmpty()) },
                isDeveloperAccount = isDeveloperAccount,
                onRefreshAccount = ::refreshAccount, onChangeEmail = ::changeEmail, onChangePassword = ::changePassword,
                message = message, name = name, category = category, price = price,
                galleryItems = galleryItems, editingProductId = editingProductId, loading = loading, productDraft = productDraft,
                accessToken = accessToken, context = context, restaurantId = selectedOwnerRestaurant?.id.orEmpty(), restaurantName = selectedOwnerRestaurant?.name.orEmpty(), restaurantJoinCode = selectedOwnerRestaurant?.joinCode.orEmpty(), onShowRestaurantCode = { showRestaurantCodeDialog = true }, onNameChange = { name = it },
                onCategoryChange = { category = it }, onPriceChange = { price = it },
                onPickImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRemoveImage = { index -> galleryItems = galleryItems.filterIndexed { i, _ -> i != index } },
                storeCurrencyCode = ownerAppearance.baseCurrencyCode,
                onStoreCurrencyChange = { code -> setOwnerAppearance { s -> s.copy(baseCurrencyCode = code, currencyLabel = RoyalCurrencyManager.fromCode(code).symbol) } },
                onEditProduct = {
                    editingProductId = it.id; name = it.name; category = it.category; price = it.price.toString(); productDraft.loadFrom(it); galleryItems = it.imageUrls
                    galleryItems = emptyList(); message = "يمكنك تعديل بيانات المنتج الآن."; section = AdminSection.PRODUCTS
                },
                onDeleteProduct = { product ->
                    val requestedRestaurantId = ownerRestaurantId
                    if (requestedRestaurantId.isNotBlank()) Thread {
                        try {
                            deleteProduct(accessToken, product.id, requestedRestaurantId)
                            val loadedProducts = loadProducts(accessToken, requestedRestaurantId)
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    products = loadedProducts
                                    message = "تم حذف المنتج بنجاح ✅"
                                }
                            }
                        } catch (e: Exception) {
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    message = e.message ?: "تعذر حذف المنتج."
                                }
                            }
                        }
                    }.start()
                },
                onSaveProduct = {
                    val requestedRestaurantId = ownerRestaurantId
                    if (requestedRestaurantId.isNotBlank()) {
                        saveProduct(
                            context,
                            accessToken,
                            name,
                            category,
                            price,
                            galleryItems,
                            editingProductId,
                            requestedRestaurantId,
                            { value ->
                                Handler(Looper.getMainLooper()).post {
                                    if (ownerRestaurantId == requestedRestaurantId) loading = value
                                }
                            },
                            { value ->
                                Handler(Looper.getMainLooper()).post {
                                    if (ownerRestaurantId == requestedRestaurantId) message = value
                                }
                            },
                            { value ->
                                Handler(Looper.getMainLooper()).post {
                                    if (ownerRestaurantId == requestedRestaurantId) products = value
                                }
                            },
                            {
                                Handler(Looper.getMainLooper()).post {
                                    if (ownerRestaurantId == requestedRestaurantId) {
                                        name = ""
                                        category = ""
                                        price = ""
                                        galleryItems = emptyList()
                                        editingProductId = null
                                        productDraft.reset()
                                    }
                                }
                            },
                            productDraft.toExtras()
                        )
                    }
                },
                onCancelEdit = { editingProductId = null; name = ""; category = ""; price = ""; galleryItems = emptyList(); message = ""; productDraft.reset() },
                onRefresh = { refreshDashboard() }, onRefreshArchive = { refreshArchive() },
                onOrderStatus = { orderId, status ->
                    val requestedRestaurantId = ownerRestaurantId
                    if (requestedRestaurantId.isNotBlank()) Thread {
                        try {
                            updateOrderStatusAsync(accessToken, orderId, status, requestedRestaurantId)
                            val loadedOrders = loadAdminOrders(accessToken, requestedRestaurantId)
                            val loadedStats = calculateSalesStats(accessToken, requestedRestaurantId)
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    orders = loadedOrders
                                    salesStats = loadedStats
                                    message = "تم تحديث حالة الطلب ✅"
                                }
                            }
                        } catch (e: Exception) {
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    message = e.message ?: "تعذر تحديث حالة الطلب."
                                }
                            }
                        }
                    }.start()
                },
                onDeleteOrder = { orderId ->
                    val requestedRestaurantId = ownerRestaurantId
                    if (requestedRestaurantId.isNotBlank()) Thread {
                        try {
                            deleteCancelledOrder(accessToken, orderId, requestedRestaurantId)
                            val loadedOrders = loadAdminOrders(accessToken, requestedRestaurantId)
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    orders = loadedOrders
                                    message = "تم حذف الطلب الملغى ✅"
                                }
                            }
                        } catch (e: Exception) {
                            Handler(Looper.getMainLooper()).post {
                                if (ownerRestaurantId == requestedRestaurantId) {
                                    message = e.message ?: "تعذر حذف الطلب."
                                }
                            }
                        }
                    }.start()
                },
                highlightedOrderId = highlightedOrderId
            )
                        }
            if (section != AdminSection.ROYAL_TV) {
            OwnerBottomNav(selected = section, onSelect = { moreOpen = false; openSection(it) }, onMore = { moreOpen = !moreOpen; menuOpen = false })
            }
        }
    }
}

}
