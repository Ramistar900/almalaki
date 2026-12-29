package com.almalaki.cafe

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val CUSTOMER_PROFILE_PREFS = "royal_customer_profile"
private const val CUSTOMER_ORDERS_PREFS = "royal_customer_orders"
private const val CUSTOMER_ORDERS_KEY = "orders_json"
private const val CUSTOMER_ACCOUNT_PREFS = "royal_customer_account"
private const val CUSTOMER_ACCOUNT_USER_KEY = "user_id"

private val CustomerRoyalGold = Color(0xFFD4AF37)
private val CustomerRoyalGoldLight = Color(0xFFFFE9A3)
private val CustomerRoyalBlack = Color(0xFF111111)
private val CustomerRoyalCream = Color(0xFFF5F0E5)
private val CustomerRoyalText = Color(0xFF171717)
private val CustomerRoyalMuted = Color(0xFF777777)

data class RoyalCustomerProfile(
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val fulfillmentType: String = "داخل المحل"
)

data class RoyalCustomerOrderRecord(
    val orderNumber: String,
    val customerName: String,
    val customerPhone: String,
    val address: String,
    val fulfillmentType: String,
    val totalAmount: Double,
    val createdAt: Long = System.currentTimeMillis(),
    val items: List<RoyalInvoiceItem> = emptyList()
)

fun loadRoyalCustomerProfile(context: Context): RoyalCustomerProfile {
    val preferences = context.getSharedPreferences(
        CUSTOMER_PROFILE_PREFS,
        Context.MODE_PRIVATE
    )

    val accountId = context.getSharedPreferences(CUSTOMER_ACCOUNT_PREFS, Context.MODE_PRIVATE)
        .getString(CUSTOMER_ACCOUNT_USER_KEY, "").orEmpty()
    if (accountId.isNotBlank() && accountId != RoyalSupabaseAuth.currentUserId()) {
        return RoyalCustomerProfile()
    }

    return RoyalCustomerProfile(
        name = preferences.getString("name", "").orEmpty(),
        phone = preferences.getString("phone", "").orEmpty(),
        address = preferences.getString("address", "").orEmpty(),
        fulfillmentType = preferences.getString(
            "fulfillment_type",
            "داخل المحل"
        ).orEmpty().ifBlank { "داخل المحل" }
    )
}

fun saveRoyalCustomerProfile(
    context: Context,
    profile: RoyalCustomerProfile
) {
    context.getSharedPreferences(
        CUSTOMER_PROFILE_PREFS,
        Context.MODE_PRIVATE
    ).edit()
        .putString("name", profile.name.trim())
        .putString("phone", profile.phone.trim())
        .putString("address", profile.address.trim())
        .putString("fulfillment_type", profile.fulfillmentType)
        .apply()
    RoyalSupabaseAuth.currentUserId()?.let { userId ->
        context.getSharedPreferences(CUSTOMER_ACCOUNT_PREFS, Context.MODE_PRIVATE)
            .edit().putString(CUSTOMER_ACCOUNT_USER_KEY, userId).apply()
    }
}

fun prepareRoyalCustomerLocalAccount(context: Context, userId: String) {
    val accountPrefs = context.getSharedPreferences(CUSTOMER_ACCOUNT_PREFS, Context.MODE_PRIVATE)
    val previousUserId = accountPrefs.getString(CUSTOMER_ACCOUNT_USER_KEY, "").orEmpty()
    if (previousUserId != userId) {
        context.getSharedPreferences(CUSTOMER_PROFILE_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences(CUSTOMER_ORDERS_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        saveRoyalLinkedRestaurants(context, emptyList())
        setCustomerLinkedRestaurant(context, false)
        setCustomerLinkedDefaultRestaurant(context, false)
        saveRoyalActiveRestaurant(context, RoyalLinkedRestaurant(ROYAL_DEFAULT_RESTAURANT_ID, "الملكي"))
        accountPrefs.edit().putString(CUSTOMER_ACCOUNT_USER_KEY, userId).apply()
    }
}

fun clearRoyalCustomerLocalAccount(context: Context) {
    context.getSharedPreferences(CUSTOMER_PROFILE_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    context.getSharedPreferences(CUSTOMER_ORDERS_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    context.getSharedPreferences(CUSTOMER_ACCOUNT_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    saveRoyalLinkedRestaurants(context, emptyList())
    setCustomerLinkedRestaurant(context, false)
        setCustomerLinkedDefaultRestaurant(context, false)
    saveRoyalActiveRestaurant(context, RoyalLinkedRestaurant(ROYAL_DEFAULT_RESTAURANT_ID, "الملكي"))
}

fun loadRoyalCustomerOrders(context: Context): List<RoyalCustomerOrderRecord> {
    val accountId = context.getSharedPreferences(CUSTOMER_ACCOUNT_PREFS, Context.MODE_PRIVATE)
        .getString(CUSTOMER_ACCOUNT_USER_KEY, "").orEmpty()
    if (accountId.isNotBlank() && accountId != RoyalSupabaseAuth.currentUserId()) return emptyList()

    val raw = context.getSharedPreferences(
        CUSTOMER_ORDERS_PREFS,
        Context.MODE_PRIVATE
    ).getString(CUSTOMER_ORDERS_KEY, "[]") ?: "[]"

    return runCatching {
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val order = array.optJSONObject(index) ?: continue
                val itemArray = order.optJSONArray("items") ?: JSONArray()
                val items = buildList {
                    for (itemIndex in 0 until itemArray.length()) {
                        val item = itemArray.optJSONObject(itemIndex) ?: continue
                        add(
                            RoyalInvoiceItem(
                                name = item.optString("name"),
                                quantity = item.optInt("quantity"),
                                unitPrice = item.optDouble("unitPrice")
                            )
                        )
                    }
                }

                add(
                    RoyalCustomerOrderRecord(
                        orderNumber = order.optString("orderNumber"),
                        customerName = order.optString("customerName"),
                        customerPhone = order.optString("customerPhone"),
                        address = order.optString("address"),
                        fulfillmentType = order.optString("fulfillmentType"),
                        totalAmount = order.optDouble("totalAmount"),
                        createdAt = order.optLong("createdAt"),
                        items = items
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

fun saveRoyalCustomerOrder(
    context: Context,
    newOrder: RoyalCustomerOrderRecord
): Boolean {
    val savedOrders = loadRoyalCustomerOrders(context)
        .filterNot { it.orderNumber == newOrder.orderNumber }

    // يحتفظ التطبيق بآخر 30 طلبًا على الجهاز.
    val ordersToSave = (listOf(newOrder) + savedOrders).take(30)
    val array = JSONArray()

    ordersToSave.forEach { order ->
        val items = JSONArray()
        order.items.forEach { item ->
            items.put(
                JSONObject()
                    .put("name", item.name)
                    .put("quantity", item.quantity)
                    .put("unitPrice", item.unitPrice)
            )
        }

        array.put(
            JSONObject()
                .put("orderNumber", order.orderNumber)
                .put("customerName", order.customerName)
                .put("customerPhone", order.customerPhone)
                .put("address", order.address)
                .put("fulfillmentType", order.fulfillmentType)
                .put("totalAmount", order.totalAmount)
                .put("createdAt", order.createdAt)
                .put("items", items)
        )
    }

    val ordersSaved = context.getSharedPreferences(
        CUSTOMER_ORDERS_PREFS,
        Context.MODE_PRIVATE
    ).edit()
        .putString(CUSTOMER_ORDERS_KEY, array.toString())
        .commit()

    if (!ordersSaved) return false

    val userId = RoyalSupabaseAuth.currentUserId()
    return if (userId != null) {
        context.getSharedPreferences(CUSTOMER_ACCOUNT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(CUSTOMER_ACCOUNT_USER_KEY, userId)
            .commit()
    } else {
        true
    }
}

@Composable
fun RoyalCustomerAccountDialog(
    isDarkMode: Boolean,
    profile: RoyalCustomerProfile,
    onDismiss: () -> Unit,
    onSave: (RoyalCustomerProfile) -> Unit,
    onManageRestaurants: () -> Unit
) {
    val panelColor = if (isDarkMode) CustomerRoyalBlack else Color.White
    val primaryText = if (isDarkMode) Color.White else CustomerRoyalText
    val secondaryText = if (isDarkMode) Color(0xFFBDBDBD) else CustomerRoyalMuted

    var name by remember(profile) { mutableStateOf(profile.name) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var address by remember(profile) { mutableStateOf(profile.address) }
    var fulfillmentType by remember(profile) {
        mutableStateOf(profile.fulfillmentType.ifBlank { "داخل المحل" })
    }
    var validationMessage by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = panelColor,
        title = {
            Text(
                text = "حسابي",
                color = CustomerRoyalGold,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "احفظ بياناتك لتسهيل تجهيز طلباتك القادمة.",
                    color = secondaryText,
                    fontSize = 13.sp
                )

                TextButton(
                    onClick = onManageRestaurants,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "مطاعمي المرتبطة وتبديل المتجر",
                        color = CustomerRoyalGold,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationMessage = "" },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("اسم العميل") }
                ,
                    colors = royalOutlinedTextFieldColors()
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; validationMessage = "" },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("رقم الهاتف") }
                ,
                    colors = royalOutlinedTextFieldColors()
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("عنوان التوصيل (اختياري)") }
                ,
                    colors = royalOutlinedTextFieldColors()
                )

                Text(
                    text = "طريقة الطلب الافتراضية",
                    color = primaryText,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { fulfillmentType = "داخل المحل" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (fulfillmentType == "داخل المحل") "✓ داخل المحل" else "داخل المحل",
                            color = if (fulfillmentType == "داخل المحل") CustomerRoyalGold else primaryText
                        )
                    }

                    TextButton(
                        onClick = { fulfillmentType = "توصيل إلى المنزل" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (fulfillmentType == "توصيل إلى المنزل") "✓ توصيل" else "توصيل",
                            color = if (fulfillmentType == "توصيل إلى المنزل") CustomerRoyalGold else primaryText
                        )
                    }
                }

                if (validationMessage.isNotBlank()) {
                    Text(
                        text = validationMessage,
                        color = Color(0xFFD32F2F),
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(2.dp))

                Text(
                    text = "تُحفظ بيانات الحساب وسجل الطلبات على هذا الجهاز.",
                    color = secondaryText,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) {
                        validationMessage = "اكتب اسم العميل أولًا."
                    } else if (phone.isBlank()) {
                        validationMessage = "اكتب رقم الهاتف أولًا."
                    } else {
                        onSave(
                            RoyalCustomerProfile(
                                name = name.trim(),
                                phone = phone.trim(),
                                address = address.trim(),
                                fulfillmentType = fulfillmentType
                            )
                        )
                    }
                }
            ) {
                Text("حفظ البيانات", color = CustomerRoyalGold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = secondaryText)
            }
        }
    )
}

@Composable
fun RoyalCustomerOrdersDialog(
    isDarkMode: Boolean,
    orders: List<RoyalCustomerOrderRecord>,
    onDismiss: () -> Unit
) {
    val panelColor = if (isDarkMode) CustomerRoyalBlack else Color.White
    val primaryText = if (isDarkMode) Color.White else CustomerRoyalText
    val secondaryText = if (isDarkMode) Color(0xFFBDBDBD) else CustomerRoyalMuted

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = panelColor,
        title = {
            Text(
                text = "طلباتي",
                color = CustomerRoyalGold,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (orders.isEmpty()) {
                Text(
                    text = "لا توجد طلبات محفوظة بعد. ستظهر هنا الطلبات التي ترسلها من هذا الجهاز.",
                    color = secondaryText,
                    fontSize = 14.sp
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 470.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    orders.forEach { order ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = CustomerRoyalGold.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(
                                    color = if (isDarkMode) Color(0xFF19151D) else CustomerRoyalCream,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "رقم الطلب: ${order.orderNumber}",
                                color = CustomerRoyalGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )

                            Text(
                                text = "التاريخ: ${SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault()).format(Date(order.createdAt))}",
                                color = secondaryText,
                                fontSize = 12.sp
                            )

                            Text(
                                text = "النوع: ${order.fulfillmentType}",
                                color = primaryText,
                                fontSize = 12.sp
                            )

                            Text(
                                text = "الإجمالي: ${String.format(Locale.US, "%.2f", order.totalAmount)}",
                                color = primaryText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )

                            order.items.forEach { item ->
                                Text(
                                    text = "• ${item.name} × ${item.quantity}",
                                    color = secondaryText,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = CustomerRoyalGold)
            }
        }
    )
}


private enum class RoyalAccountPage {
    HOME, REGISTER_METHODS, SIGN_IN, EMAIL_REGISTER
}

/**
 * بوابة حساب العميل: بريد إلكتروني أو WhatsApp OTP.
 * لا تعتبر إدخال الهاتف وحده دليلاً على ملكية الرقم.
 */
@Composable
fun RoyalCustomerAccountPortal(
    isDarkMode: Boolean,
    onDismiss: () -> Unit,
    onCustomerDetails: () -> Unit,
    ownerWhatsAppPhone: String = "",
    onContactOwner: () -> Unit = {},
    onAuthChanged: () -> Unit = {},
    onOrdersClick: () -> Unit = {},
    onReservationClick: () -> Unit = {},
    onManageRestaurants: () -> Unit = {}
) {
    var page by remember { mutableStateOf(RoyalAccountPage.HOME) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var isAuthenticated by remember { mutableStateOf(RoyalSupabaseAuth.currentUserId() != null) }
    var signedInLabel by remember {
        mutableStateOf(RoyalSupabaseAuth.currentEmail() ?: "حساب عميل موثّق")
    }
    val coroutineScope = rememberCoroutineScope()

    fun authenticated() {
        isAuthenticated = true
        signedInLabel = RoyalSupabaseAuth.currentEmail()
            ?: RoyalSupabaseAuth.currentUserId()
            ?: "حساب عميل موثّق"
        statusMessage = "تم تسجيل الدخول بنجاح."
        page = RoyalAccountPage.HOME
        onAuthChanged()
    }

    fun goBack() {
        when (page) {
            RoyalAccountPage.HOME -> onDismiss()
            RoyalAccountPage.REGISTER_METHODS,
            RoyalAccountPage.SIGN_IN -> page = RoyalAccountPage.HOME
            RoyalAccountPage.EMAIL_REGISTER -> page = RoyalAccountPage.REGISTER_METHODS
        }
        statusMessage = ""
    }

    LaunchedEffect(Unit) {
        RoyalSupabaseAuth.sessionStatusEvents().collect {
            if (RoyalSupabaseAuth.currentUserId() != null && !isAuthenticated) {
                authenticated()
            }
        }
    }

    val title = when (page) {
        RoyalAccountPage.HOME -> "حسابي"
        RoyalAccountPage.REGISTER_METHODS -> "إنشاء حساب"
        RoyalAccountPage.SIGN_IN -> "الدخول إلى حسابي"
        RoyalAccountPage.EMAIL_REGISTER -> "التسجيل بالبريد الإلكتروني"
    }

    AuthDialog(
        onDismiss = onDismiss,
        title = title,
        footerText = if (page == RoyalAccountPage.HOME) "إغلاق" else "رجوع",
        onFooter = ::goBack
    ) {
        when (page) {
            RoyalAccountPage.HOME -> {
                if (isAuthenticated) {
                    AccountProfileCard(label = signedInLabel)

                    AccountSectionLabel("اختصارات")
                    AuthOutlineButton("طلباتي") {
                        onOrdersClick()
                    }
                    AuthOutlineButton("احجز طاولة") {
                        onReservationClick()
                    }

                    AccountSectionLabel("بياناتي")
                    AuthOutlineButton("بياناتي") {
                        onCustomerDetails()
                    }
                    AuthOutlineButton("المطاعم المرتبطة") {
                        onManageRestaurants()
                    }

                    if (ownerWhatsAppPhone.isNotBlank()) {
                        AccountSectionLabel("الدعم")
                        AuthOutlineButton("تواصل مع مالك المتجر عبر WhatsApp") {
                            onContactOwner()
                        }
                    }

                    AccountSectionLabel("الخصوصية")
                    CustomerPrivacyNotice()

                    AccountSectionLabel("الجلسة")
                    AuthOutlineButton(if (isBusy) "جارٍ تسجيل الخروج..." else "تسجيل الخروج") {
                        if (!isBusy) {
                            isBusy = true
                            coroutineScope.launch {
                                try {
                                    RoyalSupabaseAuth.signOut()
                                    isAuthenticated = false
                                    signedInLabel = ""
                                    statusMessage = "تم تسجيل الخروج."
                                    onAuthChanged()
                                } catch (error: Exception) {
                                    statusMessage = error.message ?: "تعذر تسجيل الخروج."
                                } finally {
                                    isBusy = false
                                }
                            }
                        }
                    }

                    AccountSectionLabel("منطقة الخطر")
                    if (!confirmDelete) {
                        AuthOutlineButton("حذف الحساب") {
                            statusMessage = ""
                            confirmDelete = true
                        }
                    } else {
                        AuthMutedText("سيُحذف حسابك وبياناتك الشخصية نهائياً ولا يمكن التراجع عن ذلك. الطلبات السابقة تبقى لدى المتجر دون ربطها بحسابك.")
                        AuthPrimaryButton(
                            label = if (isBusy) "جارٍ حذف الحساب..." else "تأكيد حذف الحساب نهائياً",
                            enabled = !isBusy
                        ) {
                            if (!isBusy) {
                                isBusy = true
                                coroutineScope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            RoyalCustomerCloud.deleteAccount()
                                        }
                                        RoyalSupabaseAuth.signOut()
                                        isAuthenticated = false
                                        signedInLabel = ""
                                        confirmDelete = false
                                        statusMessage = "تم حذف الحساب."
                                        onAuthChanged()
                                    } catch (error: Exception) {
                                        statusMessage = error.message ?: "تعذر حذف الحساب."
                                    } finally {
                                        isBusy = false
                                    }
                                }
                            }
                        }
                        AuthOutlineButton("إلغاء") {
                            confirmDelete = false
                        }
                    }
                } else {
                    AuthMutedText("أنشئ حسابك أو ادخل إلى حسابك لحفظ بياناتك ومطاعمك وطلباتك على أجهزتك.")
                    AuthPrimaryButton("إنشاء حساب") {
                        statusMessage = ""
                        page = RoyalAccountPage.REGISTER_METHODS
                    }
                    AuthOutlineButton("الدخول إلى حسابي") {
                        statusMessage = ""
                        page = RoyalAccountPage.SIGN_IN
                    }
                }
            }

            RoyalAccountPage.REGISTER_METHODS -> {
                AuthMutedText("اختر وسيلة إنشاء الحساب.")
                AuthProviderButton(
                    label = "البريد الإلكتروني",
                    icon = { AuthEnvelopeIcon() }
                ) {
                    email = ""
                    password = ""
                    statusMessage = ""
                    page = RoyalAccountPage.EMAIL_REGISTER
                }
            }

            RoyalAccountPage.SIGN_IN,
            RoyalAccountPage.EMAIL_REGISTER -> {
                val registering = page == RoyalAccountPage.EMAIL_REGISTER
                AuthMutedText(
                    if (registering) "استخدم بريدًا إلكترونيًا صالحًا وكلمة مرور لا تقل عن 8 أحرف."
                    else "أدخل بيانات حسابك المسجّل."
                )
                AuthField(
                    value = email,
                    onValueChange = { email = it; statusMessage = "" },
                    placeholder = "البريد الإلكتروني",
                    icon = { AuthEnvelopeIcon() },
                    keyboardType = KeyboardType.Email
                )
                AuthField(
                    value = password,
                    onValueChange = { password = it; statusMessage = "" },
                    placeholder = "كلمة المرور",
                    icon = { AuthLockIcon() },
                    isPassword = true
                )
                AuthPrimaryButton(
                    label = when {
                        isBusy && registering -> "جارٍ إنشاء الحساب..."
                        isBusy -> "جارٍ تسجيل الدخول..."
                        registering -> "إنشاء الحساب"
                        else -> "تسجيل الدخول"
                    },
                    enabled = !isBusy
                ) {
                    if (email.isBlank() || (registering && password.length < 8) || (!registering && password.isBlank())) {
                        statusMessage = if (registering) {
                            "أدخل بريدًا صحيحًا وكلمة مرور لا تقل عن 8 أحرف."
                        } else {
                            "أدخل البريد الإلكتروني وكلمة المرور."
                        }
                    } else {
                        isBusy = true
                        statusMessage = ""
                        coroutineScope.launch {
                            try {
                                if (registering) {
                                    RoyalSupabaseAuth.register(email, password)
                                    if (RoyalSupabaseAuth.currentUserId() == null) {
                                        RoyalSupabaseAuth.signIn(email, password)
                                    }
                                    if (RoyalSupabaseAuth.currentUserId() != null) {
                                        authenticated()
                                    } else {
                                        throw IllegalStateException("لم يتم إنشاء جلسة للحساب. تحقق من إعداد المصادقة وحاول مجدداً.")
                                    }
                                } else {
                                    RoyalSupabaseAuth.signIn(email, password)
                                    authenticated()
                                }
                            } catch (error: Exception) {
                                statusMessage = customerAuthErrorArabic(error.message, "تعذر تسجيل الدخول. حاول مرة أخرى.")
                                    ?: "تعذر إكمال العملية. تحقق من البيانات والاتصال."
                            } finally {
                                isBusy = false
                            }
                        }
                    }
                }
                if (!registering) {
                    AuthLink(label = "نسيت كلمة المرور؟", color = AuthGold, enabled = !isBusy) {
                        if (email.isBlank()) {
                            statusMessage = "أدخل بريدك الإلكتروني لاستعادة كلمة المرور."
                        } else {
                            isBusy = true
                            coroutineScope.launch {
                                try {
                                    RoyalSupabaseAuth.sendPasswordReset(email)
                                    statusMessage = "تم إرسال رابط تعيين كلمة المرور إلى بريدك الإلكتروني."
                                } catch (error: Exception) {
                                    statusMessage = customerAuthErrorArabic(error.message, "تعذر إرسال رابط الاستعادة. حاول مرة أخرى.")
                                        ?: "تعذر إرسال طلب الاستعادة."
                                } finally {
                                    isBusy = false
                                }
                            }
                        }
                    }
                }
            }
        }

        if (statusMessage.isNotBlank()) {
            AuthMutedText(statusMessage)
        }
    }
}

@Composable
private fun AccountProfileCard(label: String) {
    val initial = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "؟"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF15130F), RoundedCornerShape(16.dp))
            .border(1.dp, AuthGold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(AuthGold, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = initial, color = Color(0xFF070706), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = AuthGold,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(text = "حساب عميل موثّق", color = AuthMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun AccountSectionLabel(text: String) {
    Text(
        text = text,
        color = AuthMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    )
}

@Composable
private fun CustomerPrivacyNotice() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFE8F5E9), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFFC8E6C9), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(modifier = Modifier.height(34.dp).fillMaxWidth(0.13f)) {
            val shield = Path().apply {
                moveTo(size.width * 0.5f, size.height * 0.04f)
                cubicTo(size.width * 0.68f, size.height * 0.16f, size.width * 0.86f, size.height * 0.17f, size.width * 0.9f, size.height * 0.2f)
                lineTo(size.width * 0.86f, size.height * 0.58f)
                cubicTo(size.width * 0.82f, size.height * 0.78f, size.width * 0.62f, size.height * 0.92f, size.width * 0.5f, size.height * 0.98f)
                cubicTo(size.width * 0.38f, size.height * 0.92f, size.width * 0.18f, size.height * 0.78f, size.width * 0.14f, size.height * 0.58f)
                lineTo(size.width * 0.1f, size.height * 0.2f)
                cubicTo(size.width * 0.32f, size.height * 0.17f, size.width * 0.32f, size.height * 0.16f, size.width * 0.5f, size.height * 0.04f)
                close()
            }
            drawPath(shield, Color(0xFFD4AF37))
            val check = Path().apply {
                moveTo(size.width * 0.3f, size.height * 0.51f)
                lineTo(size.width * 0.45f, size.height * 0.66f)
                lineTo(size.width * 0.72f, size.height * 0.36f)
            }
            drawPath(
                path = check,
                color = Color.White,
                style = Stroke(
                    width = size.minDimension * 0.095f,
                    cap = StrokeCap.Round
                )
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "خصوصيتك وأمانك مهمّان لنا",
                color = Color(0xFF1B5E20),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            Text(
                text = "نحترم خصوصيتك؛ لا نصل إلى صورك أو ملفاتك أو جهات اتصالك. وتُستخدم معلومات حسابك لتقديم خدمات الملكي فقط.",
                color = Color(0xFF285B35),
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }
    }
}

/** يحوّل أخطاء Supabase إلى رسالة عربية مفهومة دون عرض الرابط أو الترويسات. */
private fun customerAuthErrorArabic(raw: String?, fallback: String): String {
    val text = raw.orEmpty()
    return when {
        text.contains("Invalid login credentials", ignoreCase = true) ||
            text.contains("invalid_credentials", ignoreCase = true) ->
            "البريد الإلكتروني أو كلمة المرور غير صحيحة."
        text.contains("Email not confirmed", ignoreCase = true) ->
            "لم يتم تأكيد البريد الإلكتروني بعد."
        text.contains("rate limit", ignoreCase = true) || text.contains("too many", ignoreCase = true) ->
            "محاولات كثيرة. انتظر قليلاً ثم أعد المحاولة."
        text.contains("Unable to resolve", ignoreCase = true) || text.contains("timeout", ignoreCase = true) ->
            "تعذر الاتصال بالخادم. تحقق من الإنترنت."
        text.contains("أدخل") -> text.take(220)
        else -> fallback
    }
}
