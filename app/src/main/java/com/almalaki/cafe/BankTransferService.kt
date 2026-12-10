package com.almalaki.cafe

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

private const val BANK_TRANSFER_BUCKET = "bank-transfer-receipts"
private const val BANK_TRANSFER_MAX_RECEIPT_BYTES = 5 * 1024 * 1024

data class BankTransferAccount(
    val beneficiaryName: String,
    val iban: String
)

data class BankTransferReceipt(
    val orderId: Long,
    val orderNumber: String,
    val storagePath: String,
    val status: String,
    val submittedAt: String
)

/**
 * All privileged decisions remain in PostgreSQL RPCs/RLS. The Android client
 * only forwards the signed-in user's JWT and never receives a service key.
 */
private fun bankTransferRequest(
    accessToken: String,
    method: String,
    endpoint: String,
    body: String? = null,
    contentType: String = "application/json"
): String {
    require(accessToken.isNotBlank()) { "جلسة تسجيل الدخول غير متوفرة." }
    val connection = URL("${ADMIN_SUPABASE_URL}/$endpoint")
        .openConnection() as HttpURLConnection
    try {
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.doOutput = body != null
        connection.setRequestProperty("apikey", ADMIN_SUPABASE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("Content-Type", contentType)
        if (body != null) {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = connection.responseCode
        val response = (
            if (code in 200..299) connection.inputStream else connection.errorStream
        )?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            throw Exception("تعذر إتمام عملية التحويل (HTTP $code).")
        }
        return response
    } finally {
        connection.disconnect()
    }
}

fun loadBankTransferAccount(accessToken: String, restaurantCode: String): BankTransferAccount {
    val response = bankTransferRequest(
        accessToken,
        "POST",
        "rest/v1/rpc/get_bank_transfer_details",
        JSONObject().put("p_code", restaurantCode.trim().uppercase()).toString()
    )
    val row = JSONArray(response).optJSONObject(0)
        ?: throw Exception("لم يتم إعداد حساب التحويل لهذا المتجر بعد.")
    val name = row.optString("beneficiary_name").trim()
    val iban = row.optString("iban").trim()
    if (name.isBlank() || iban.isBlank()) {
        throw Exception("بيانات حساب المتجر البنكي غير مكتملة.")
    }
    return BankTransferAccount(name, iban)
}

fun saveBankTransferAccount(
    accessToken: String,
    restaurantId: String,
    beneficiaryName: String,
    iban: String
) {
    val normalizedIban = iban.filterNot(Char::isWhitespace).uppercase()
    if (beneficiaryName.trim().length !in 2..120) {
        throw Exception("أدخل اسم صاحب الحساب كما يظهر لدى البنك.")
    }
    if (!normalizedIban.matches(Regex("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}"))) {
        throw Exception("صيغة IBAN غير صحيحة.")
    }
    bankTransferRequest(
        accessToken,
        "POST",
        "rest/v1/rpc/save_restaurant_bank_account",
        JSONObject()
            .put("p_restaurant_id", restaurantId)
            .put("p_beneficiary_name", beneficiaryName.trim())
            .put("p_iban", normalizedIban)
            .toString()
    )
}

fun uploadBankTransferReceipt(
    accessToken: String,
    orderNumber: String,
    restaurantId: String,
    orderId: Long,
    customerUserId: String,
    bytes: ByteArray,
    mimeType: String
): String {
    if (bytes.isEmpty() || bytes.size > BANK_TRANSFER_MAX_RECEIPT_BYTES) {
        throw Exception("حجم صورة الإيصال يجب ألا يتجاوز 5 ميغابايت.")
    }
    if (mimeType !in setOf("image/jpeg", "image/png", "image/webp")) {
        throw Exception("اختر صورة إيصال بصيغة JPG أو PNG أو WebP.")
    }
    if (orderId <= 0 || restaurantId.isBlank() || customerUserId.isBlank()) {
        throw Exception("بيانات الطلب أو الحساب غير مكتملة.")
    }

    val extension = when (mimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> "jpg"
    }
    val path = "$restaurantId/$orderId/$customerUserId/${UUID.randomUUID()}.$extension"
    val encodedPath = path.split("/").joinToString("/") {
        java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20")
    }
    val connection = URL(
        "${ADMIN_SUPABASE_URL}/storage/v1/object/$BANK_TRANSFER_BUCKET/$encodedPath"
    ).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 20000
        connection.readTimeout = 30000
        connection.doOutput = true
        connection.setRequestProperty("apikey", ADMIN_SUPABASE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Content-Type", mimeType)
        connection.setRequestProperty("x-upsert", "false")
        connection.outputStream.use { it.write(bytes) }
        if (connection.responseCode !in 200..299) {
            throw Exception("تعذر رفع صورة الإيصال إلى التخزين الخاص.")
        }
    } finally {
        connection.disconnect()
    }

    // Registration checks the authenticated owner of the object and the exact
    // order/store/customer relationship before moving the order to review.
    bankTransferRequest(
        accessToken,
        "POST",
        "rest/v1/rpc/register_bank_transfer_receipt",
        JSONObject()
            .put("p_order_number", orderNumber)
            .put("p_storage_path", path)
            .put("p_mime_type", mimeType)
            .toString()
    )
    return path
}

fun reviewBankTransferReceipt(
    accessToken: String,
    orderId: Long,
    approve: Boolean,
    note: String = ""
) {
    bankTransferRequest(
        accessToken,
        "POST",
        "rest/v1/rpc/review_bank_transfer_receipt",
        JSONObject()
            .put("p_order_id", orderId)
            .put("p_approve", approve)
            .put("p_note", note.take(500))
            .toString()
    )
}

fun createBankTransferReceiptSignedUrl(
    accessToken: String,
    storagePath: String
): String {
    val encodedPath = storagePath.split("/").joinToString("/") {
        java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20")
    }
    val response = bankTransferRequest(
        accessToken,
        "POST",
        "storage/v1/object/sign/$BANK_TRANSFER_BUCKET/$encodedPath",
        JSONObject().put("expiresIn", 300).toString()
    )
    val signedPath = JSONObject(response).optString("signedURL")
    if (signedPath.isBlank()) throw Exception("تعذر إنشاء رابط مؤقت لعرض الإيصال.")
    return if (signedPath.startsWith("http")) signedPath else "${ADMIN_SUPABASE_URL}/storage/v1$signedPath"
}

const val BANK_TRANSFER_CUSTOMER_REASSURANCE =
    "بياناتك وصورة الإيصال محفوظة في مساحة خاصة ومحمية، ولا يمكن للعملاء الآخرين أو المتاجر الأخرى الاطلاع عليها. لن نعتبر التحويل مدفوعًا بمجرد رفع الصورة؛ سيبقى الطلب قيد المراجعة حتى يتحقق صاحب المتجر من وصول المبلغ إلى حسابه البنكي."

fun loadOwnerBankTransferAccount(accessToken: String, restaurantId: String): BankTransferAccount? {
    val encodedId = java.net.URLEncoder.encode(restaurantId, "UTF-8")
    val response = bankTransferRequest(
        accessToken,
        "GET",
        "rest/v1/restaurant_bank_accounts?select=beneficiary_name,iban&restaurant_id=eq.$encodedId"
    )
    val rows = JSONArray(response)
    if (rows.length() == 0) return null
    val row = rows.getJSONObject(0)
    return BankTransferAccount(
        row.optString("beneficiary_name"),
        row.optString("iban")
    )
}

data class BankTransferUploadTarget(
    val orderId: Long,
    val restaurantId: String
)

fun loadBankTransferUploadTarget(
    accessToken: String,
    orderNumber: String,
    customerUserId: String
): BankTransferUploadTarget {
    val encodedOrder = java.net.URLEncoder.encode(orderNumber, "UTF-8")
    val encodedUser = java.net.URLEncoder.encode(customerUserId, "UTF-8")
    val response = bankTransferRequest(
        accessToken,
        "GET",
        "rest/v1/orders?select=id,restaurant_id&order_number=eq.$encodedOrder&customer_user_id=eq.$encodedUser&payment_method=eq.bank_transfer"
    )
    val row = JSONArray(response).optJSONObject(0)
        ?: throw Exception("تعذر العثور على الطلب المرتبط بحسابك.")
    val orderId = row.optLong("id", 0L)
    val restaurantId = row.optString("restaurant_id")
    if (orderId <= 0 || restaurantId.isBlank()) {
        throw Exception("بيانات الطلب غير مكتملة لرفع الإيصال.")
    }
    return BankTransferUploadTarget(orderId, restaurantId)
}

fun loadBankTransferReceiptPath(accessToken: String, orderId: Long): String? {
    val response = bankTransferRequest(
        accessToken,
        "GET",
        "rest/v1/bank_transfer_receipts?select=storage_path&order_id=eq.$orderId&limit=1"
    )
    return JSONArray(response).optJSONObject(0)?.optString("storage_path")
        ?.takeIf { it.isNotBlank() }
}
