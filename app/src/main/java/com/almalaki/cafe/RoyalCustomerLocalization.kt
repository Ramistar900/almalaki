package com.almalaki.cafe

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.MessageDigest

enum class RoyalCustomerLanguage(val code: String, val nativeName: String) {
    ARABIC("ar", "العربية"),
    ENGLISH("en", "English"),
    TURKISH("tr", "Türkçe"),
    FRENCH("fr", "Français")
}

/** Customer language is private to the signed-in customer, never shared with the store owner. */
object RoyalCustomerLocalization {
    private val current = MutableStateFlow(RoyalCustomerLanguage.ARABIC)
    val language: StateFlow<RoyalCustomerLanguage> = current

    private fun preferenceName(customerId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((customerId.ifBlank { "guest" }).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "royal_customer_language_${digest.take(32)}"
    }

    fun load(context: Context, customerId: String?) {
        val id = customerId?.takeIf { it.isNotBlank() } ?: "guest"
        val code = context.getSharedPreferences(preferenceName(id), Context.MODE_PRIVATE)
            .getString("language", "ar")
        current.value = RoyalCustomerLanguage.entries.firstOrNull { it.code == code }
            ?: RoyalCustomerLanguage.ARABIC
    }

    fun set(context: Context, customerId: String?, language: RoyalCustomerLanguage) {
        val id = customerId?.takeIf { it.isNotBlank() } ?: "guest"
        context.getSharedPreferences(preferenceName(id), Context.MODE_PRIVATE)
            .edit().putString("language", language.code).apply()
        current.value = language
    }

    fun translate(source: String, language: RoyalCustomerLanguage): String {
        if (language == RoyalCustomerLanguage.ARABIC || source.isBlank()) return source
        val trimmed = source.trim()
        val translated = translations[language]?.get(trimmed)
            ?: supplementalTranslations[language]?.get(trimmed)
            ?: finalTranslations[language]?.get(trimmed)
            ?: sharingAndResetTranslations[language]?.get(trimmed)
        if (translated != null) return source.replace(trimmed, translated)
        val dynamic = when {
            Regex("^\\d+ منتجات$").matches(trimmed) -> {
                val count = trimmed.substringBefore(' ')
                when (language) {
                    RoyalCustomerLanguage.ENGLISH -> "$count products"
                    RoyalCustomerLanguage.TURKISH -> "$count ürün"
                    RoyalCustomerLanguage.FRENCH -> "$count produits"
                    else -> source
                }
            }
            trimmed.startsWith("رقم الطلب: ") -> prefix(language, "Order number: ", "Sipariş no: ", "N° de commande : ") + trimmed.substringAfter("رقم الطلب: ")
            trimmed.startsWith("التاريخ: ") -> prefix(language, "Date: ", "Tarih: ", "Date : ") + trimmed.substringAfter("التاريخ: ")
            trimmed.startsWith("النوع: ") -> prefix(language, "Type: ", "Tür: ", "Type : ") + value(language, trimmed.substringAfter("النوع: "))
            trimmed.startsWith("الإجمالي: ") -> prefix(language, "Total: ", "Toplam: ", "Total : ") + trimmed.substringAfter("الإجمالي: ")
            trimmed.startsWith("الهاتف: ") -> prefix(language, "Phone: ", "Telefon: ", "Téléphone : ") + trimmed.substringAfter("الهاتف: ")
            trimmed.startsWith("الموعد: ") -> prefix(language, "Appointment: ", "Randevu: ", "Rendez-vous : ") + trimmed.substringAfter("الموعد: ")
            trimmed.startsWith("عدد الأشخاص: ") -> prefix(language, "Guests: ", "Kişi sayısı: ", "Personnes : ") + trimmed.substringAfter("عدد الأشخاص: ")
            trimmed.startsWith("ملاحظة العميل: ") -> prefix(language, "Customer note: ", "Müşteri notu: ", "Note du client : ") + trimmed.substringAfter("ملاحظة العميل: ")
            trimmed.startsWith("الحالة: ") -> prefix(language, "Status: ", "Durum: ", "Statut : ") + value(language, trimmed.substringAfter("الحالة: "))
            trimmed.startsWith("تعتيم الخلفية: ") -> prefix(language, "Background dimming: ", "Arka plan karartma: ", "Assombrissement : ") + trimmed.substringAfter("تعتيم الخلفية: ")
            trimmed.startsWith("تم الاتصال بـ ") -> prefix(language, "Connected to ", "Bağlandı: ", "Connecté à ") + trimmed.substringAfter("تم الاتصال بـ ")
            trimmed.startsWith("مرحباً، أتواصل معكم بخصوص متجر ") -> prefix(language, "Hello, I am contacting you about the store ", "Merhaba, mağaza hakkında sizinle iletişime geçiyorum: ", "Bonjour, je vous contacte au sujet de la boutique ") + trimmed.substringAfter("مرحباً، أتواصل معكم بخصوص متجر ")
            trimmed.startsWith("تعذر التعامل مع الأقسام (HTTP ") -> prefix(language, "Could not load sections (HTTP ", "Bölümler yüklenemedi (HTTP ", "Impossible de charger les sections (HTTP ") + trimmed.substringAfter("تعذر التعامل مع الأقسام (HTTP ")
            else -> null
        }
        if (dynamic != null) return source.replace(trimmed, dynamic)
        // Keep customer-entered content, product names and store branding intact.
        return source
    }

    private fun prefix(language: RoyalCustomerLanguage, en: String, tr: String, fr: String): String =
        when (language) {
            RoyalCustomerLanguage.ENGLISH -> en
            RoyalCustomerLanguage.TURKISH -> tr
            RoyalCustomerLanguage.FRENCH -> fr
            RoyalCustomerLanguage.ARABIC -> ""
        }

    private fun value(language: RoyalCustomerLanguage, source: String): String {
        val map = when (language) {
            RoyalCustomerLanguage.ENGLISH -> mapOf("داخل المحل" to "In-store", "داخل المتجر" to "In-store", "توصيل" to "Delivery", "بانتظار التأكيد" to "Awaiting confirmation", "مؤكد" to "Confirmed", "مرفوض" to "Declined")
            RoyalCustomerLanguage.TURKISH -> mapOf("داخل المحل" to "Mağazada", "داخل المتجر" to "Mağazada", "توصيل" to "Teslimat", "بانتظار التأكيد" to "Onay bekliyor", "مؤكد" to "Onaylandı", "مرفوض" to "Reddedildi")
            RoyalCustomerLanguage.FRENCH -> mapOf("داخل المحل" to "Sur place", "داخل المتجر" to "En boutique", "توصيل" to "Livraison", "بانتظار التأكيد" to "En attente de confirmation", "مؤكد" to "Confirmé", "مرفوض" to "Refusé")
            RoyalCustomerLanguage.ARABIC -> emptyMap()
        }
        return map[source] ?: source
    }

    private val translations: Map<RoyalCustomerLanguage, Map<String, String>> = mapOf(
        RoyalCustomerLanguage.ENGLISH to mapOf(
            "حسابي" to "My account", "طلباتي" to "My orders", "السلة" to "Cart",
            "القائمة" to "Menu", "المتجر" to "Store", "مركز الخيارات" to "Options center",
            "الإعدادات" to "Settings", "رجوع" to "Back", "إغلاق" to "Close",
            "متابعة" to "Continue", "تحديث" to "Refresh", "بحث عن منتج" to "Search products",
            "ابحث عن منتج..." to "Search for a product...", "اكتب اسم المنتج..." to "Enter a product name...",
            "شراء" to "Buy", "الإجمالي" to "Total", "المبلغ المطلوب" to "Amount due",
            "عرض المشتريات" to "View cart", "🛒 سلة المشتريات" to "🛒 Shopping cart",
            "اختياراتك الملكية" to "Your selections", "السلة فارغة" to "Your cart is empty",
            "أضف منتجاتك المفضلة للمتابعة" to "Add your favourite products to continue",
            "متابعة التسوق" to "Continue shopping", "متابعة الطلب" to "Continue to checkout",
            "حسابك وطلباتك وتفضيلاتك في مكان واحد" to "Your account, orders and preferences in one place",
            "حسابي" to "My account", "طلباتي وفواتيري" to "My orders and invoices",
            "الوضع الفاتح" to "Light mode", "الوضع الليلي" to "Dark mode",
            "الخط التطبيق" to "App font", "الخط العربي" to "Arabic font", "الخط الإنجليزي" to "English font",
            "🎨 تخصيص مظهرك الشخصي" to "🎨 Personalise your appearance",
            "هذه الخيارات محفوظة لحسابك وحدك ولا تغيّر مظهر المتجر أو بقية العملاء." to "These settings are saved only to your account and do not affect the store or other customers.",
            "🖼️ اختيار صورة من المعرض" to "🖼️ Choose a photo from gallery",
            "استعادة" to "Reset", "مكتبة الخلفيات الجاهزة" to "Background presets",
            "لون الواجهة" to "Interface colour", "ملاءمة الصورة" to "Image fit",
            "موضع الصورة" to "Image position", "ملء الشاشة" to "Fill screen",
            "إظهار كاملة" to "Fit entire image", "تمديد" to "Stretch",
            "أعلى" to "Top", "وسط" to "Center", "أسفل" to "Bottom",
            "تطبيق المظهر الشخصي" to "Apply personal appearance",
            "تم تطبيق المظهر على حسابك فقط ✓" to "Appearance applied to your account only ✓",
            "أخبار المتجر" to "Store news", "معلومات التطبيق ومشاركته" to "App information and sharing",
            "سياسة الخصوصية" to "Privacy policy", "تواصل مع المطوّر" to "Contact the developer",
            "حسناً" to "OK", "يرجى الربط" to "Please link a store",
            "رمز المتجر" to "Store code", "ربط المتجر" to "Link store",
            "التحقق والربط" to "Verify and link", "اختر المتجر الحالي" to "Select current store",
            "المتجر المعروض الآن" to "Currently displayed store", "عرض" to "View",
            "نجاح" to "Success", "تم ربط المتجر بنجاح" to "Store linked successfully",
            "تم إرسال طلب الحجز، بانتظار تأكيد المتجر." to "Reservation request sent; awaiting store confirmation.",
            "حجز طاولة" to "Book a table", "الاسم" to "Name", "رقم الهاتف" to "Phone number",
            "التاريخ (YYYY-MM-DD)" to "Date (YYYY-MM-DD)", "الوقت (HH:MM)" to "Time (HH:MM)",
            "عدد الأشخاص (1–20)" to "Number of guests (1–20)", "ملاحظة (اختياري)" to "Note (optional)",
            "إرسال طلب الحجز" to "Send reservation request", "إلغاء" to "Cancel",
            "بانتظار التأكيد" to "Awaiting confirmation", "مؤكد" to "Confirmed", "مرفوض" to "Declined",
            "تأكيد" to "Confirm", "رفض" to "Decline", "توصيل إلى المنزل" to "Home delivery",
            "داخل المحل" to "Dine-in", "داخل المتجر" to "In-store", "عنوان التوصيل" to "Delivery address",
            "طريقة الدفع" to "Payment method", "الدفع نقداً" to "Cash payment",
            "الدفع الإلكتروني" to "Online payment", "قريباً" to "Coming soon",
            "إكمال بيانات طلبك الملكي" to "Complete your order details", "تأكيد الطلب" to "Confirm order",
            "تم تأكيد الطلب" to "Order confirmed", "تم إرسال طلبك بنجاح" to "Your order was sent successfully",
            "رقم الطلب" to "Order number", "تسجيل الدخول" to "Sign in", "إنشاء حساب" to "Create account",
            "البريد الإلكتروني" to "Email address", "كلمة المرور" to "Password",
            "نسيت كلمة المرور؟" to "Forgot password?", "رجوع" to "Back",
            "حفظ البيانات" to "Save details", "لا توجد طلبات محفوظة بعد. ستظهر هنا الطلبات التي ترسلها من هذا الجهاز." to "No saved orders yet. Orders placed from this device will appear here.",
            "اكتب اسم العميل أولًا." to "Enter the customer name first.",
            "اكتب رقم الهاتف أولًا." to "Enter the phone number first.",
            "تعذر ربط المتجر." to "Could not link the store.",
            "تعذر تحميل منتجات المتجر." to "Could not load store products.",
            "تعذر إرسال الحجز." to "Could not send the reservation.",
            "جارٍ الإرسال..." to "Sending...", "جاري إرسال الطلب..." to "Sending order...",
            "تم إرسال طلب الاستعادة. تحقق من بريدك الإلكتروني." to "Password reset request sent. Check your email.",
            "تعذر تسجيل الدخول." to "Could not sign in.", "تعذر تسجيل الخروج." to "Could not sign out.",
            "تسجيل الخروج" to "Sign out", "تم تسجيل الخروج." to "Signed out.",
            "أخبار المتجر" to "Store news", "المتاجر المرتبطة" to "Linked stores"
        ),
        RoyalCustomerLanguage.TURKISH to mapOf(
            "حسابي" to "Hesabım", "طلباتي" to "Siparişlerim", "السلة" to "Sepet",
            "القائمة" to "Menü", "المتجر" to "Mağaza", "مركز الخيارات" to "Seçenekler merkezi",
            "الإعدادات" to "Ayarlar", "رجوع" to "Geri", "إغلاق" to "Kapat",
            "متابعة" to "Devam et", "تحديث" to "Yenile", "بحث عن منتج" to "Ürün ara",
            "ابحث عن منتج..." to "Ürün ara...", "اكتب اسم المنتج..." to "Ürün adını yazın...",
            "شراء" to "Satın al", "الإجمالي" to "Toplam", "المبلغ المطلوب" to "Ödenecek tutar",
            "عرض المشتريات" to "Sepeti görüntüle", "🛒 سلة المشتريات" to "🛒 Alışveriş sepeti",
            "اختياراتك الملكية" to "Seçimleriniz", "السلة فارغة" to "Sepetiniz boş",
            "أضف منتجاتك المفضلة للمتابعة" to "Devam etmek için favori ürünlerinizi ekleyin",
            "متابعة التسوق" to "Alışverişe devam et", "متابعة الطلب" to "Siparişe devam et",
            "حسابك وطلباتك وتفضيلاتك في مكان واحد" to "Hesabınız, siparişleriniz ve tercihleriniz tek yerde",
            "طلباتي وفواتيري" to "Siparişlerim ve faturalarım",
            "الوضع الفاتح" to "Açık tema", "الوضع الليلي" to "Koyu tema",
            "الخط العربي" to "Arapça yazı tipi", "الخط الإنجليزي" to "İngilizce yazı tipi",
            "🎨 تخصيص مظهرك الشخصي" to "🎨 Görünümünüzü kişiselleştirin",
            "هذه الخيارات محفوظة لحسابك وحدك ولا تغيّر مظهر المتجر أو بقية العملاء." to "Bu ayarlar yalnızca hesabınıza kaydedilir; mağazayı veya diğer müşterileri etkilemez.",
            "🖼️ اختيار صورة من المعرض" to "🖼️ Galeriden fotoğraf seç",
            "استعادة" to "Sıfırla", "مكتبة الخلفيات الجاهزة" to "Hazır arka planlar",
            "لون الواجهة" to "Arayüz rengi", "ملاءمة الصورة" to "Görsel sığdırma",
            "موضع الصورة" to "Görsel konumu", "ملء الشاشة" to "Ekranı doldur",
            "إظهار كاملة" to "Tamamını göster", "تمديد" to "Uzat",
            "أعلى" to "Üst", "وسط" to "Orta", "أسفل" to "Alt",
            "تطبيق المظهر الشخصي" to "Kişisel görünümü uygula",
            "تم تطبيق المظهر على حسابك فقط ✓" to "Görünüm yalnızca hesabınıza uygulandı ✓",
            "أخبار المتجر" to "Mağaza haberleri", "معلومات التطبيق ومشاركته" to "Uygulama bilgileri ve paylaşım",
            "سياسة الخصوصية" to "Gizlilik politikası", "تواصل مع المطوّر" to "Geliştiriciyle iletişim",
            "حسناً" to "Tamam", "يرجى الربط" to "Lütfen mağazayı bağlayın",
            "رمز المتجر" to "Mağaza kodu", "ربط المتجر" to "Mağazayı bağla",
            "التحقق والربط" to "Doğrula ve bağla", "اختر المتجر الحالي" to "Geçerli mağazayı seç",
            "المتجر المعروض الآن" to "Şu anda görüntülenen mağaza", "عرض" to "Görüntüle",
            "نجاح" to "Başarılı", "تم ربط المتجر بنجاح" to "Mağaza başarıyla bağlandı",
            "تم إرسال طلب الحجز، بانتظار تأكيد المتجر." to "Rezervasyon isteği gönderildi; mağazanın onayı bekleniyor.",
            "حجز طاولة" to "Masa rezervasyonu", "الاسم" to "Ad", "رقم الهاتف" to "Telefon numarası",
            "التاريخ (YYYY-MM-DD)" to "Tarih (YYYY-MM-DD)", "الوقت (HH:MM)" to "Saat (HH:MM)",
            "عدد الأشخاص (1–20)" to "Kişi sayısı (1–20)", "ملاحظة (اختياري)" to "Not (isteğe bağlı)",
            "إرسال طلب الحجز" to "Rezervasyon isteği gönder", "إلغاء" to "İptal",
            "بانتظار التأكيد" to "Onay bekliyor", "مؤكد" to "Onaylandı", "مرفوض" to "Reddedildi",
            "تأكيد" to "Onayla", "رفض" to "Reddet", "توصيل إلى المنزل" to "Eve teslimat",
            "داخل المحل" to "Mağazada", "داخل المتجر" to "Mağazada", "عنوان التوصيل" to "Teslimat adresi",
            "طريقة الدفع" to "Ödeme yöntemi", "الدفع نقداً" to "Nakit ödeme",
            "الدفع الإلكتروني" to "Online ödeme", "قريباً" to "Yakında",
            "إكمال بيانات طلبك الملكي" to "Sipariş bilgilerinizi tamamlayın", "تأكيد الطلب" to "Siparişi onayla",
            "تم تأكيد الطلب" to "Sipariş onaylandı", "تم إرسال طلبك بنجاح" to "Siparişiniz başarıyla gönderildi",
            "رقم الطلب" to "Sipariş numarası", "تسجيل الدخول" to "Giriş yap", "إنشاء حساب" to "Hesap oluştur",
            "البريد الإلكتروني" to "E-posta", "كلمة المرور" to "Şifre",
            "نسيت كلمة المرور؟" to "Şifremi unuttum?", "حفظ البيانات" to "Bilgileri kaydet",
            "لا توجد طلبات محفوظة بعد. ستظهر هنا الطلبات التي ترسلها من هذا الجهاز." to "Henüz kayıtlı sipariş yok. Bu cihazdan verdiğiniz siparişler burada görünür.",
            "اكتب اسم العميل أولًا." to "Önce müşteri adını yazın.",
            "اكتب رقم الهاتف أولًا." to "Önce telefon numarasını yazın.",
            "تعذر ربط المتجر." to "Mağaza bağlanamadı.",
            "تعذر تحميل منتجات المتجر." to "Mağaza ürünleri yüklenemedi.",
            "تعذر إرسال الحجز." to "Rezervasyon gönderilemedi.",
            "جارٍ الإرسال..." to "Gönderiliyor...", "جاري إرسال الطلب..." to "Sipariş gönderiliyor...",
            "تم إرسال طلب الاستعادة. تحقق من بريدك الإلكتروني." to "Şifre sıfırlama isteği gönderildi. E-postanızı kontrol edin.",
            "تعذر تسجيل الدخول." to "Giriş yapılamadı.", "تعذر تسجيل الخروج." to "Çıkış yapılamadı.",
            "تسجيل الخروج" to "Çıkış yap", "تم تسجيل الخروج." to "Çıkış yapıldı.",
            "المتاجر المرتبطة" to "Bağlı mağazalar"
        ),
        RoyalCustomerLanguage.FRENCH to mapOf(
            "حسابي" to "Mon compte", "طلباتي" to "Mes commandes", "السلة" to "Panier",
            "القائمة" to "Menu", "المتجر" to "Boutique", "مركز الخيارات" to "Centre des options",
            "الإعدادات" to "Paramètres", "رجوع" to "Retour", "إغلاق" to "Fermer",
            "متابعة" to "Continuer", "تحديث" to "Actualiser", "بحث عن منتج" to "Rechercher un produit",
            "ابحث عن منتج..." to "Rechercher un produit...", "اكتب اسم المنتج..." to "Saisissez le nom du produit...",
            "شراء" to "Acheter", "الإجمالي" to "Total", "المبلغ المطلوب" to "Montant dû",
            "عرض المشتريات" to "Voir le panier", "🛒 سلة المشتريات" to "🛒 Panier",
            "اختياراتك الملكية" to "Vos sélections", "السلة فارغة" to "Votre panier est vide",
            "أضف منتجاتك المفضلة للمتابعة" to "Ajoutez vos produits préférés pour continuer",
            "متابعة التسوق" to "Continuer les achats", "متابعة الطلب" to "Passer à la commande",
            "حسابك وطلباتك وتفضيلاتك في مكان واحد" to "Votre compte, vos commandes et vos préférences au même endroit",
            "طلباتي وفواتيري" to "Mes commandes et factures",
            "الوضع الفاتح" to "Mode clair", "الوضع الليلي" to "Mode sombre",
            "الخط العربي" to "Police arabe", "الخط الإنجليزي" to "Police anglaise",
            "🎨 تخصيص مظهرك الشخصي" to "🎨 Personnaliser votre apparence",
            "هذه الخيارات محفوظة لحسابك وحدك ولا تغيّر مظهر المتجر أو بقية العملاء." to "Ces réglages sont enregistrés uniquement sur votre compte et ne modifient ni la boutique ni les autres clients.",
            "🖼️ اختيار صورة من المعرض" to "🖼️ Choisir une photo de la galerie",
            "استعادة" to "Réinitialiser", "مكتبة الخلفيات الجاهزة" to "Fonds prédéfinis",
            "لون الواجهة" to "Couleur de l’interface", "ملاءمة الصورة" to "Ajustement de l’image",
            "موضع الصورة" to "Position de l’image", "ملء الشاشة" to "Remplir l’écran",
            "إظهار كاملة" to "Afficher entièrement", "تمديد" to "Étirer",
            "أعلى" to "Haut", "وسط" to "Centre", "أسفل" to "Bas",
            "تطبيق المظهر الشخصي" to "Appliquer l’apparence personnelle",
            "تم تطبيق المظهر على حسابك فقط ✓" to "Apparence appliquée à votre compte uniquement ✓",
            "أخبار المتجر" to "Actualités de la boutique", "معلومات التطبيق ومشاركته" to "Informations et partage de l’application",
            "سياسة الخصوصية" to "Politique de confidentialité", "تواصل مع المطوّر" to "Contacter le développeur",
            "حسناً" to "OK", "يرجى الربط" to "Veuillez associer une boutique",
            "رمز المتجر" to "Code de la boutique", "ربط المتجر" to "Associer la boutique",
            "التحقق والربط" to "Vérifier et associer", "اختر المتجر الحالي" to "Choisir la boutique actuelle",
            "المتجر المعروض الآن" to "Boutique actuellement affichée", "عرض" to "Afficher",
            "نجاح" to "Succès", "تم ربط المتجر بنجاح" to "Boutique associée avec succès",
            "تم إرسال طلب الحجز، بانتظار تأكيد المتجر." to "Demande de réservation envoyée ; en attente de confirmation de la boutique.",
            "حجز طاولة" to "Réserver une table", "الاسم" to "Nom", "رقم الهاتف" to "Téléphone",
            "التاريخ (YYYY-MM-DD)" to "Date (AAAA-MM-JJ)", "الوقت (HH:MM)" to "Heure (HH:MM)",
            "عدد الأشخاص (1–20)" to "Nombre de personnes (1–20)", "ملاحظة (اختياري)" to "Note (facultatif)",
            "إرسال طلب الحجز" to "Envoyer la demande de réservation", "إلغاء" to "Annuler",
            "بانتظار التأكيد" to "En attente de confirmation", "مؤكد" to "Confirmé", "مرفوض" to "Refusé",
            "تأكيد" to "Confirmer", "رفض" to "Refuser", "توصيل إلى المنزل" to "Livraison à domicile",
            "داخل المحل" to "Sur place", "داخل المتجر" to "En boutique", "عنوان التوصيل" to "Adresse de livraison",
            "طريقة الدفع" to "Mode de paiement", "الدفع نقداً" to "Paiement en espèces",
            "الدفع الإلكتروني" to "Paiement en ligne", "قريباً" to "Bientôt",
            "إكمال بيانات طلبك الملكي" to "Complétez les détails de votre commande", "تأكيد الطلب" to "Confirmer la commande",
            "تم تأكيد الطلب" to "Commande confirmée", "تم إرسال طلبك بنجاح" to "Votre commande a été envoyée avec succès",
            "رقم الطلب" to "Numéro de commande", "تسجيل الدخول" to "Se connecter", "إنشاء حساب" to "Créer un compte",
            "البريد الإلكتروني" to "Adresse e-mail", "كلمة المرور" to "Mot de passe",
            "نسيت كلمة المرور؟" to "Mot de passe oublié ?", "حفظ البيانات" to "Enregistrer les informations",
            "لا توجد طلبات محفوظة بعد. ستظهر هنا الطلبات التي ترسلها من هذا الجهاز." to "Aucune commande enregistrée pour le moment. Les commandes passées depuis cet appareil apparaîtront ici.",
            "اكتب اسم العميل أولًا." to "Saisissez d’abord le nom du client.",
            "اكتب رقم الهاتف أولًا." to "Saisissez d’abord le numéro de téléphone.",
            "تعذر ربط المتجر." to "Impossible d’associer la boutique.",
            "تعذر تحميل منتجات المتجر." to "Impossible de charger les produits de la boutique.",
            "تعذر إرسال الحجز." to "Impossible d’envoyer la réservation.",
            "جارٍ الإرسال..." to "Envoi en cours...", "جاري إرسال الطلب..." to "Envoi de la commande...",
            "تم إرسال طلب الاستعادة. تحقق من بريدك الإلكتروني." to "Demande de réinitialisation envoyée. Consultez votre e-mail.",
            "تعذر تسجيل الدخول." to "Connexion impossible.", "تعذر تسجيل الخروج." to "Déconnexion impossible.",
            "تسجيل الخروج" to "Se déconnecter", "تم تسجيل الخروج." to "Vous êtes déconnecté.",
            "المتاجر المرتبطة" to "Boutiques associées"
        )
    )
    private val supplementalTranslations: Map<RoyalCustomerLanguage, Map<String, String>> = mapOf(
        RoyalCustomerLanguage.ENGLISH to mapOf(
            "لغة التطبيق" to "App language", "اختر لغة واجهة العميل. يُحفظ اختيارك لحسابك فقط." to "Choose the customer interface language. Your choice is saved only to your account.",
            "الكل" to "All", "منتجات أخرى" to "Other products", "اكتب اسمك." to "Enter your name.", "اكتب عنوان التوصيل." to "Enter the delivery address.",
            "تعذر حفظ محاولة الطلب بأمان. أعد المحاولة." to "Could not securely save the order attempt. Please try again.",
            "تم تسجيل الطلب على الخادم، لكن تعذر حفظ نسخة محلية آمنة. أعد المحاولة من النافذة نفسها؛ لن يُنشأ طلب مكرر." to "The order was recorded on the server, but a secure local copy could not be saved. Retry from this same window; a duplicate order will not be created.",
            "حدث خطأ أثناء إرسال الطلب." to "An error occurred while sending the order.",
            "أرسل طلب الحجز إلى المتجر، وسيؤكد المالك الموعد." to "Send a reservation request to the store; the owner will confirm the time.",
            "خطأ غير معروف" to "Unknown error", "معرّف المتجر غير صالح." to "Invalid store ID.", "جلسة المالك غير متوفرة." to "The owner session is unavailable.",
            "مطاعمي المرتبطة وتبديل المتجر" to "My linked stores and switch store", "اسم العميل" to "Customer name",
            "عنوان التوصيل (اختياري)" to "Delivery address (optional)", "طريقة الطلب الافتراضية" to "Default order method",
            "تُحفظ بيانات الحساب وسجل الطلبات على هذا الجهاز." to "Account details and order history are saved on this device.",
            "حساب عميل موثّق" to "Verified customer account", "تم تسجيل الدخول بنجاح." to "Signed in successfully.",
            "التسجيل بالبريد الإلكتروني" to "Sign up with email", "الدخول عبر WhatsApp" to "Sign in with WhatsApp",
            "أنت مسجّل الدخول إلى حساب العميل." to "You are signed in to your customer account.",
            "تواصل مع مالك المتجر عبر WhatsApp" to "Contact the store owner on WhatsApp", "بياناتي والمتاجر المرتبطة" to "My details and linked stores",
            "أنشئ حسابك أو ادخل إلى حسابك لحفظ بياناتك ومطاعمك وطلباتك على أجهزتك." to "Create an account or sign in to keep your details, stores and orders on your devices.",
            "اختر وسيلة إنشاء الحساب." to "Choose how to create your account.",
            "استخدم بريدًا إلكترونيًا صالحًا وكلمة مرور لا تقل عن 8 أحرف." to "Use a valid email address and a password of at least 8 characters.",
            "أدخل بيانات حسابك المسجّل." to "Enter your registered account details.",
            "أدخل بريدًا صحيحًا وكلمة مرور لا تقل عن 8 أحرف." to "Enter a valid email and a password of at least 8 characters.",
            "أدخل البريد الإلكتروني وكلمة المرور." to "Enter your email address and password.",
            "تم إنشاء الحساب. افتح رسالة تأكيد البريد ثم سجّل الدخول." to "Account created. Open the email confirmation message, then sign in.",
            "تعذر إكمال العملية. تحقق من البيانات والاتصال." to "Could not complete the operation. Check your details and connection.",
            "جارٍ إنشاء الحساب..." to "Creating account...", "جارٍ تسجيل الدخول..." to "Signing in...",
            "أدخل بريدك الإلكتروني لاستعادة كلمة المرور." to "Enter your email address to reset your password.",
            "تعذر إرسال طلب الاستعادة." to "Could not send the reset request.",
            "أدخل رقم WhatsApp بصيغته الدولية، وسنرسل رمز تحقق لمرة واحدة." to "Enter your WhatsApp number in international format and we will send a one-time verification code.",
            "رقم الهاتف الدولي، مثال +905XXXXXXXXX" to "International phone number, e.g. +905XXXXXXXXX",
            "رمز التحقق المكوّن من 6 أرقام" to "6-digit verification code",
            "تم طلب إرسال الرمز. أدخل الرمز الذي وصلك عبر WhatsApp." to "Code requested. Enter the code you received on WhatsApp.",
            "تعذر إرسال رمز WhatsApp. تحقق من إعداد الخدمة." to "Could not send the WhatsApp code. Check the service configuration.",
            "أدخل رمز التحقق كاملاً." to "Enter the complete verification code.",
            "رمز التحقق غير صحيح أو انتهت صلاحيته." to "The verification code is incorrect or has expired.",
            "جارٍ إرسال الرمز..." to "Sending code...", "جارٍ التحقق..." to "Verifying...",
            "تحقق والدخول" to "Verify and sign in", "إرسال رمز WhatsApp" to "Send WhatsApp code", "تغيير رقم الهاتف" to "Change phone number",
            "خصوصيتك وأمانك مهمّان لنا" to "Your privacy and security matter to us",
            "نحترم خصوصيتك؛ لا نصل إلى صورك أو ملفاتك أو جهات اتصالك. وتُستخدم معلومات حسابك لتقديم خدمات الملكي فقط." to "We respect your privacy. We do not access your photos, files or contacts. Your account information is used only to provide the Almalaki service.",
            "طريقة استلام الطلب" to "Order fulfilment method", "استلام طلبك من المتجر" to "Pick up your order at the store",
            "يصلك الطلب إلى عنوانك" to "Your order will be delivered to your address",
            "عند الاستلام أو داخل المتجر" to "On delivery or in-store",
            "الدفع الإلكتروني قريباً، يمكنك إكمال طلبك بالدفع النقدي حالياً." to "Online payment is coming soon. You can complete your order with cash for now.",
            "الإجمالي المطلوب" to "Total due", "أكمل بيانات طلبك الملكي" to "Complete your order details",
            "رقم الهاتف (اختياري)" to "Phone number (optional)", "لا توجد حجوزات حالياً." to "There are no reservations at the moment.",
            "تعذر تحميل الحجوزات." to "Could not load reservations.",
            "تطبيق" to "Apply", "إعدادات الملكي" to "Almalaki settings", "الأخبار والإشعارات" to "News and notifications",
            "تظهر رسائل وأخبار المتجر عبر الشريط الإخباري في الواجهة الرئيسية." to "Store messages and news appear in the news ticker on the home screen.",
            "تطبيق الملكي" to "Almalaki app", "واجهة العميل لعرض قائمة المتجر وإرسال الطلبات ومتابعة سجلها." to "Customer interface to view the store menu, place orders and track order history.",
            "تعرف على البيانات التي يستخدمها التطبيق وكيفية التعامل معها" to "Learn what data the app uses and how it is handled",
            "المعلومات التي قد نستخدمها" to "Information we may use", "لماذا نستخدم بياناتك؟" to "Why do we use your data?",
            "مشاركة المعلومات" to "Sharing information", "حماية بياناتك والتحكم بها" to "Protecting and controlling your data",
            "الاستفسارات والخصوصية" to "Questions and privacy", "إرسال رسالة إلى فريق تطبيق الملكي" to "Send a message to the Almalaki app team",
            "حسناً" to "OK", "خط النظام" to "System font",
            "اختر الخط الذي تريد استخدامه كخط افتراضي للتطبيق. " to "Choose the font you want to use as the app default.",
            "يمكن إضافة خطوط جديدة لاحقًا إلى النظام." to "New fonts can be added to the system later.",
            "سيتم حفظ اختيارك على الجهاز." to "Your choice will be saved on this device.",
            "أهلاً بكم في المتجر" to "Welcome to the store", "إدارة حسابك وتفضيلات التطبيق" to "Manage your account and app preferences",
            "الحساب والإدارة" to "Account and management", "دخول المالك" to "Owner sign-in",
            "إدارة المتجر والمنتجات والطلبات" to "Manage the store, products and orders", "الخطوط ومشاركة التطبيق" to "Fonts and app sharing",
            "طعمٌ يستحقُ التجربة" to "A taste worth trying", "احجز طاولة" to "Book a table",
            "مطاعمي المرتبطة" to "My linked stores",
            "اختر متجرًا لعرض قائمته، أو أدخل رمزًا دائمًا لربط متجر جديد." to "Choose a store to view its menu, or enter a permanent code to link a new store.",
            "رمز المتجر، مثل ROYAL-…" to "Store code, e.g. ROYAL-…", "نجاح" to "Success",
            "اختر المتجر الحالي" to "Choose current store", "المتجر المعروض الآن" to "Currently displayed store",
            "هذه معاينة فقط؛ اضغط تطبيق لحفظها لحسابك." to "Preview only; tap Apply to save it to your account.",
            "تعذر حفظ الصورة المختارة." to "Could not save the selected image.",
            "معاينة الخلفية الشخصية" to "Personal background preview", "الخلفية الجاهزة المختارة" to "Selected preset background",
            "ستعود إلى مظهر المتجر عند الضغط على تطبيق." to "The store appearance will be restored when you tap Apply.",
            "الملكية" to "Royal", "ملمس فاخر" to "Luxury texture", "بنر ملكي" to "Royal banner", "علوي" to "Top",
            "ذهبي" to "Gold", "فيروزي" to "Turquoise", "أخضر" to "Green", "أزرق" to "Blue", "بنفسجي" to "Purple", "أحمر" to "Red", "أبيض" to "White",
            "💾  حفظ الخطوط" to "💾  Save fonts", "إنشاء الحساب" to "Create account", "التواصل مع المطوّر" to "Contact the developer",
            "سيظهر البريد هنا بعد إضافته من قسم المطوّر" to "The email address will appear here once added by the developer.",
            "لم يضف المطوّر عنوان Gmail بعد. يمكن إضافته أو تغييره لاحقاً من قسم المطوّر." to "The developer has not added a Gmail address yet. It can be added or changed later in the developer section.",
            "رسالة إلى مطوّر تطبيق الملكي" to "Message to the Almalaki app developer",
            "تعذر فتح تطبيق البريد على هذا الجهاز. تأكد من وجود تطبيق بريد مثبت." to "Could not open the mail app on this device. Make sure an email app is installed.",
            "الملكي — تجربة تسوّق وطلب أكثر سهولة" to "Almalaki — a simpler shopping and ordering experience",
            "قد نعالج بيانات الحساب التي تقدمها مثل الاسم ورقم الهاتف والعنوان، وبيانات المتجر الذي تختاره، ومعلومات الطلبات والفواتير اللازمة لتقديم الخدمة." to "We may process account details you provide, such as your name, phone number and address, information about your selected store, and order and invoice details needed to provide the service.",
            "نستخدمها لإنشاء الحساب وربطه بالمتجر، واستقبال الطلبات وتنفيذها ومتابعتها، وإظهار سجل الطلبات، وتقديم المساعدة عند الحاجة." to "We use this information to create your account and link it to a store, receive and fulfil orders, show your order history, and provide assistance when needed.",
            "تُشارك تفاصيل الطلب مع المتجر الذي اخترته بالقدر اللازم لتنفيذه. وقد تُعالج بعض البيانات عبر مزودي الخدمات التقنية اللازمة لتشغيل التطبيق. لا نبيع بيانات المستخدمين ولا نؤجرها." to "Order details are shared with the store you selected only as needed to fulfil the order. Some data may be processed by technical service providers required to operate the app. We do not sell or rent user data.",
            "نعمل على قصر استخدام البيانات على أغراض تشغيل التطبيق وتقديم الخدمة، ونتخذ إجراءات تقنية وتنظيمية مناسبة لحمايتها. يمكنك مراجعة معلومات حسابك وتحديث المتاح منها من داخل التطبيق. لا توجد وسيلة نقل أو تخزين إلكتروني تضمن الحماية المطلقة." to "We limit data use to operating the app and providing the service, and apply appropriate technical and organisational safeguards. You can review and update available account information in the app. No electronic transfer or storage method can guarantee absolute security.",
            "للاستفسار عن الخصوصية أو طلب المساعدة، استخدم خيار «تواصل مع المطوّر» أسفل هذه الصفحة." to "For privacy questions or help, use the Contact the developer option at the bottom of this page.",
            "التواصل مع مطوّر الملكي" to "Contact the Almalaki developer", "سحر الشرق يبدأ من دمشق" to "The magic of the East begins in Damascus",
            "تعذر قراءة الصورة" to "Could not read the image"
        ),
        RoyalCustomerLanguage.TURKISH to mapOf(
            "لغة التطبيق" to "Uygulama dili", "اختر لغة واجهة العميل. يُحفظ اختيارك لحسابك فقط." to "Müşteri arayüzü dilini seçin. Seçiminiz yalnızca hesabınıza kaydedilir.",
            "الكل" to "Tümü", "منتجات أخرى" to "Diğer ürünler", "اكتب اسمك." to "Adınızı yazın.", "اكتب عنوان التوصيل." to "Teslimat adresini yazın.",
            "تعذر حفظ محاولة الطلب بأمان. أعد المحاولة." to "Sipariş denemesi güvenli şekilde kaydedilemedi. Tekrar deneyin.",
            "تم تسجيل الطلب على الخادم، لكن تعذر حفظ نسخة محلية آمنة. أعد المحاولة من النافذة نفسها؛ لن يُنشأ طلب مكرر." to "Sipariş sunucuya kaydedildi ancak güvenli yerel kopya oluşturulamadı. Aynı pencereden tekrar deneyin; yinelenen sipariş oluşturulmaz.",
            "حدث خطأ أثناء إرسال الطلب." to "Sipariş gönderilirken bir hata oluştu.",
            "أرسل طلب الحجز إلى المتجر، وسيؤكد المالك الموعد." to "Mağazaya rezervasyon isteği gönderin; saat mağaza sahibi tarafından onaylanacaktır.",
            "خطأ غير معروف" to "Bilinmeyen hata", "معرّف المتجر غير صالح." to "Mağaza kimliği geçersiz.", "جلسة المالك غير متوفرة." to "Mağaza sahibinin oturumu kullanılamıyor.",
            "مطاعمي المرتبطة وتبديل المتجر" to "Bağlı mağazalarım ve mağaza değiştir", "اسم العميل" to "Müşteri adı",
            "عنوان التوصيل (اختياري)" to "Teslimat adresi (isteğe bağlı)", "طريقة الطلب الافتراضية" to "Varsayılan sipariş yöntemi",
            "تُحفظ بيانات الحساب وسجل الطلبات على هذا الجهاز." to "Hesap bilgileriniz ve sipariş geçmişiniz bu cihazda saklanır.",
            "حساب عميل موثّق" to "Doğrulanmış müşteri hesabı", "تم تسجيل الدخول بنجاح." to "Başarıyla giriş yapıldı.",
            "التسجيل بالبريد الإلكتروني" to "E-posta ile kaydol", "الدخول عبر WhatsApp" to "WhatsApp ile giriş yap",
            "أنت مسجّل الدخول إلى حساب العميل." to "Müşteri hesabınıza giriş yaptınız.",
            "تواصل مع مالك المتجر عبر WhatsApp" to "Mağaza sahibiyle WhatsApp üzerinden iletişim kurun", "بياناتي والمتاجر المرتبطة" to "Bilgilerim ve bağlı mağazalar",
            "أنشئ حسابك أو ادخل إلى حسابك لحفظ بياناتك ومطاعمك وطلباتك على أجهزتك." to "Bilgilerinizi, mağazalarınızı ve siparişlerinizi cihazlarınızda saklamak için hesap oluşturun veya giriş yapın.",
            "اختر وسيلة إنشاء الحساب." to "Hesap oluşturma yöntemini seçin.",
            "استخدم بريدًا إلكترونيًا صالحًا وكلمة مرور لا تقل عن 8 أحرف." to "Geçerli bir e-posta ve en az 8 karakterli bir şifre kullanın.",
            "أدخل بيانات حسابك المسجّل." to "Kayıtlı hesap bilgilerinizi girin.",
            "أدخل بريدًا صحيحًا وكلمة مرور لا تقل عن 8 أحرف." to "Geçerli bir e-posta ve en az 8 karakterli bir şifre girin.",
            "أدخل البريد الإلكتروني وكلمة المرور." to "E-posta adresinizi ve şifrenizi girin.",
            "تم إنشاء الحساب. افتح رسالة تأكيد البريد ثم سجّل الدخول." to "Hesap oluşturuldu. E-posta onay iletisini açın ve giriş yapın.",
            "تعذر إكمال العملية. تحقق من البيانات والاتصال." to "İşlem tamamlanamadı. Bilgilerinizi ve bağlantınızı kontrol edin.",
            "جارٍ إنشاء الحساب..." to "Hesap oluşturuluyor...", "جارٍ تسجيل الدخول..." to "Giriş yapılıyor...",
            "أدخل بريدك الإلكتروني لاستعادة كلمة المرور." to "Şifrenizi sıfırlamak için e-posta adresinizi girin.",
            "تعذر إرسال طلب الاستعادة." to "Sıfırlama isteği gönderilemedi.",
            "أدخل رقم WhatsApp بصيغته الدولية، وسنرسل رمز تحقق لمرة واحدة." to "WhatsApp numaranızı uluslararası biçimde girin; tek kullanımlık doğrulama kodu gönderelim.",
            "رقم الهاتف الدولي، مثال +905XXXXXXXXX" to "Uluslararası telefon numarası, ör. +905XXXXXXXXX",
            "رمز التحقق المكوّن من 6 أرقام" to "6 haneli doğrulama kodu",
            "تم طلب إرسال الرمز. أدخل الرمز الذي وصلك عبر WhatsApp." to "Kod istendi. WhatsApp üzerinden gelen kodu girin.",
            "تعذر إرسال رمز WhatsApp. تحقق من إعداد الخدمة." to "WhatsApp kodu gönderilemedi. Hizmet ayarlarını kontrol edin.",
            "أدخل رمز التحقق كاملاً." to "Doğrulama kodunun tamamını girin.",
            "رمز التحقق غير صحيح أو انتهت صلاحيته." to "Doğrulama kodu yanlış veya süresi dolmuş.",
            "جارٍ إرسال الرمز..." to "Kod gönderiliyor...", "جارٍ التحقق..." to "Doğrulanıyor...",
            "تحقق والدخول" to "Doğrula ve giriş yap", "إرسال رمز WhatsApp" to "WhatsApp kodu gönder", "تغيير رقم الهاتف" to "Telefon numarasını değiştir",
            "خصوصيتك وأمانك مهمّان لنا" to "Gizliliğiniz ve güvenliğiniz bizim için önemlidir",
            "نحترم خصوصيتك؛ لا نصل إلى صورك أو ملفاتك أو جهات اتصالك. وتُستخدم معلومات حسابك لتقديم خدمات الملكي فقط." to "Gizliliğinize saygı duyuyoruz; fotoğraflarınıza, dosyalarınıza veya kişilerinize erişmeyiz. Hesap bilgileriniz yalnızca Almalaki hizmeti için kullanılır.",
            "طريقة استلام الطلب" to "Sipariş teslim yöntemi", "استلام طلبك من المتجر" to "Siparişinizi mağazadan teslim alın",
            "يصلك الطلب إلى عنوانك" to "Siparişiniz adresinize teslim edilir", "عند الاستلام أو داخل المتجر" to "Teslim alırken veya mağazada",
            "الدفع الإلكتروني قريباً، يمكنك إكمال طلبك بالدفع النقدي حالياً." to "Online ödeme yakında. Şimdilik siparişinizi nakit ödeme ile tamamlayabilirsiniz.",
            "الإجمالي المطلوب" to "Ödenecek toplam", "أكمل بيانات طلبك الملكي" to "Sipariş bilgilerinizi tamamlayın",
            "رقم الهاتف (اختياري)" to "Telefon numarası (isteğe bağlı)", "لا توجد حجوزات حالياً." to "Şu anda rezervasyon yok.",
            "تعذر تحميل الحجوزات." to "Rezervasyonlar yüklenemedi.", "تطبيق" to "Uygula",
            "إعدادات الملكي" to "Almalaki ayarları", "الأخبار والإشعارات" to "Haberler ve bildirimler",
            "تظهر رسائل وأخبار المتجر عبر الشريط الإخباري في الواجهة الرئيسية." to "Mağaza mesajları ve haberleri ana ekrandaki haber bandında gösterilir.",
            "تطبيق الملكي" to "Almalaki uygulaması", "واجهة العميل لعرض قائمة المتجر وإرسال الطلبات ومتابعة سجلها." to "Mağaza menüsünü görüntülemek, sipariş vermek ve sipariş geçmişini takip etmek için müşteri arayüzü.",
            "تعرف على البيانات التي يستخدمها التطبيق وكيفية التعامل معها" to "Uygulamanın kullandığı veriler ve işlenme biçimleri hakkında bilgi edinin",
            "المعلومات التي قد نستخدمها" to "Kullanabileceğimiz bilgiler", "لماذا نستخدم بياناتك؟" to "Verilerinizi neden kullanıyoruz?",
            "مشاركة المعلومات" to "Bilgilerin paylaşılması", "حماية بياناتك والتحكم بها" to "Verilerinizi koruma ve kontrol etme",
            "الاستفسارات والخصوصية" to "Sorular ve gizlilik", "إرسال رسالة إلى فريق تطبيق الملكي" to "Almalaki uygulama ekibine mesaj gönder",
            "حسناً" to "Tamam", "خط النظام" to "Sistem yazı tipi",
            "اختر الخط الذي تريد استخدامه كخط افتراضي للتطبيق. " to "Uygulamanın varsayılan yazı tipi olarak kullanmak istediğiniz yazı tipini seçin.",
            "يمكن إضافة خطوط جديدة لاحقًا إلى النظام." to "Sisteme daha sonra yeni yazı tipleri eklenebilir.",
            "سيتم حفظ اختيارك على الجهاز." to "Seçiminiz bu cihaza kaydedilir.",
            "أهلاً بكم في المتجر" to "Mağazamıza hoş geldiniz", "إدارة حسابك وتفضيلات التطبيق" to "Hesabınızı ve uygulama tercihlerinizi yönetin",
            "الحساب والإدارة" to "Hesap ve yönetim", "دخول المالك" to "Mağaza sahibi girişi",
            "إدارة المتجر والمنتجات والطلبات" to "Mağazayı, ürünleri ve siparişleri yönetin", "الخطوط ومشاركة التطبيق" to "Yazı tipleri ve uygulama paylaşımı",
            "طعمٌ يستحقُ التجربة" to "Denemeye değer bir lezzet", "احجز طاولة" to "Masa ayırt",
            "مطاعمي المرتبطة" to "Bağlı mağazalarım",
            "اختر متجرًا لعرض قائمته، أو أدخل رمزًا دائمًا لربط متجر جديد." to "Menüsünü görüntülemek için bir mağaza seçin veya yeni mağaza bağlamak için kalıcı kod girin.",
            "رمز المتجر، مثل ROYAL-…" to "Mağaza kodu, ör. ROYAL-…", "نجاح" to "Başarılı",
            "اختر المتجر الحالي" to "Geçerli mağazayı seç", "المتجر المعروض الآن" to "Şu anda görüntülenen mağaza",
            "هذه معاينة فقط؛ اضغط تطبيق لحفظها لحسابك." to "Bu yalnızca önizlemedir; hesabınıza kaydetmek için Uygula'ya dokunun.",
            "تعذر حفظ الصورة المختارة." to "Seçilen fotoğraf kaydedilemedi.",
            "معاينة الخلفية الشخصية" to "Kişisel arka plan önizlemesi", "الخلفية الجاهزة المختارة" to "Seçilen hazır arka plan",
            "ستعود إلى مظهر المتجر عند الضغط على تطبيق." to "Uygula'ya bastığınızda mağaza görünümüne dönülür.",
            "الملكية" to "Kraliyet", "ملمس فاخر" to "Lüks doku", "بنر ملكي" to "Kraliyet afişi", "علوي" to "Üst",
            "ذهبي" to "Altın", "فيروزي" to "Turkuaz", "أخضر" to "Yeşil", "أزرق" to "Mavi", "بنفسجي" to "Mor", "أحمر" to "Kırmızı", "أبيض" to "Beyaz",
            "💾  حفظ الخطوط" to "💾  Yazı tiplerini kaydet", "إنشاء الحساب" to "Hesap oluştur", "التواصل مع المطوّر" to "Geliştiriciyle iletişim",
            "سيظهر البريد هنا بعد إضافته من قسم المطوّر" to "Geliştirici eklediğinde e-posta adresi burada görünür.",
            "لم يضف المطوّر عنوان Gmail بعد. يمكن إضافته أو تغييره لاحقاً من قسم المطوّر." to "Geliştirici henüz Gmail adresi eklemedi. Daha sonra geliştirici bölümünden eklenebilir veya değiştirilebilir.",
            "رسالة إلى مطوّر تطبيق الملكي" to "Almalaki uygulama geliştiricisine mesaj",
            "تعذر فتح تطبيق البريد على هذا الجهاز. تأكد من وجود تطبيق بريد مثبت." to "Bu cihazda e-posta uygulaması açılamadı. Bir e-posta uygulamasının yüklü olduğundan emin olun.",
            "الملكي — تجربة تسوّق وطلب أكثر سهولة" to "Almalaki — daha kolay alışveriş ve sipariş deneyimi",
            "قد نعالج بيانات الحساب التي تقدمها مثل الاسم ورقم الهاتف والعنوان، وبيانات المتجر الذي تختاره، ومعلومات الطلبات والفواتير اللازمة لتقديم الخدمة." to "Adınız, telefon numaranız ve adresiniz gibi sağladığınız hesap bilgilerini, seçtiğiniz mağaza bilgilerini ve hizmet için gereken sipariş ve fatura bilgilerini işleyebiliriz.",
            "نستخدمها لإنشاء الحساب وربطه بالمتجر، واستقبال الطلبات وتنفيذها ومتابعتها، وإظهار سجل الطلبات، وتقديم المساعدة عند الحاجة." to "Bu bilgileri hesap oluşturmak ve mağazaya bağlamak, siparişleri almak, hazırlamak ve takip etmek, sipariş geçmişini göstermek ve gerektiğinde destek sağlamak için kullanırız.",
            "تُشارك تفاصيل الطلب مع المتجر الذي اخترته بالقدر اللازم لتنفيذه. وقد تُعالج بعض البيانات عبر مزودي الخدمات التقنية اللازمة لتشغيل التطبيق. لا نبيع بيانات المستخدمين ولا نؤجرها." to "Sipariş ayrıntıları yalnızca yerine getirilmesi için gerekli olduğu ölçüde seçtiğiniz mağazayla paylaşılır. Bazı veriler uygulamayı çalıştırmak için gereken teknik hizmet sağlayıcılar tarafından işlenebilir. Kullanıcı verilerini satmayız veya kiralamayız.",
            "نعمل على قصر استخدام البيانات على أغراض تشغيل التطبيق وتقديم الخدمة، ونتخذ إجراءات تقنية وتنظيمية مناسبة لحمايتها. يمكنك مراجعة معلومات حسابك وتحديث المتاح منها من داخل التطبيق. لا توجد وسيلة نقل أو تخزين إلكتروني تضمن الحماية المطلقة." to "Verileri uygulamayı işletmek ve hizmet sunmak amacıyla sınırlandırır, korumak için uygun teknik ve idari önlemler alırız. Hesap bilgilerinizi uygulama içinden inceleyebilir ve güncelleyebilirsiniz. Hiçbir elektronik aktarım veya depolama yöntemi mutlak güvenlik garanti etmez.",
            "للاستفسار عن الخصوصية أو طلب المساعدة، استخدم خيار «تواصل مع المطوّر» أسفل هذه الصفحة." to "Gizlilik soruları veya yardım için sayfanın altındaki Geliştiriciyle iletişim seçeneğini kullanın.",
            "التواصل مع مطوّر الملكي" to "Almalaki geliştiricisiyle iletişim", "سحر الشرق يبدأ من دمشق" to "Doğu'nun büyüsü Şam'da başlar",
            "تعذر قراءة الصورة" to "Görsel okunamadı"
        ),
        RoyalCustomerLanguage.FRENCH to mapOf(
            "لغة التطبيق" to "Langue de l’application", "اختر لغة واجهة العميل. يُحفظ اختيارك لحسابك فقط." to "Choisissez la langue de l’interface client. Votre choix est enregistré uniquement sur votre compte.",
            "الكل" to "Tout", "منتجات أخرى" to "Autres produits", "اكتب اسمك." to "Saisissez votre nom.", "اكتب عنوان التوصيل." to "Saisissez l’adresse de livraison.",
            "تعذر حفظ محاولة الطلب بأمان. أعد المحاولة." to "Impossible d’enregistrer la tentative de commande en toute sécurité. Réessayez.",
            "تم تسجيل الطلب على الخادم، لكن تعذر حفظ نسخة محلية آمنة. أعد المحاولة من النافذة نفسها؛ لن يُنشأ طلب مكرر." to "La commande a été enregistrée sur le serveur, mais sa copie locale sécurisée n’a pas pu être sauvegardée. Réessayez dans cette même fenêtre ; aucune commande en double ne sera créée.",
            "حدث خطأ أثناء إرسال الطلب." to "Une erreur s’est produite lors de l’envoi de la commande.",
            "أرسل طلب الحجز إلى المتجر، وسيؤكد المالك الموعد." to "Envoyez une demande de réservation à la boutique ; le propriétaire confirmera l’horaire.",
            "خطأ غير معروف" to "Erreur inconnue", "معرّف المتجر غير صالح." to "Identifiant de boutique invalide.", "جلسة المالك غير متوفرة." to "La session du propriétaire est indisponible.",
            "مطاعمي المرتبطة وتبديل المتجر" to "Mes boutiques associées et changer de boutique", "اسم العميل" to "Nom du client",
            "عنوان التوصيل (اختياري)" to "Adresse de livraison (facultatif)", "طريقة الطلب الافتراضية" to "Mode de commande par défaut",
            "تُحفظ بيانات الحساب وسجل الطلبات على هذا الجهاز." to "Les informations du compte et l’historique des commandes sont enregistrés sur cet appareil.",
            "حساب عميل موثّق" to "Compte client vérifié", "تم تسجيل الدخول بنجاح." to "Connexion réussie.",
            "التسجيل بالبريد الإلكتروني" to "S’inscrire par e-mail", "الدخول عبر WhatsApp" to "Se connecter avec WhatsApp",
            "أنت مسجّل الدخول إلى حساب العميل." to "Vous êtes connecté à votre compte client.",
            "تواصل مع مالك المتجر عبر WhatsApp" to "Contacter le propriétaire de la boutique sur WhatsApp", "بياناتي والمتاجر المرتبطة" to "Mes informations et boutiques associées",
            "أنشئ حسابك أو ادخل إلى حسابك لحفظ بياناتك ومطاعمك وطلباتك على أجهزتك." to "Créez un compte ou connectez-vous pour conserver vos informations, boutiques et commandes sur vos appareils.",
            "اختر وسيلة إنشاء الحساب." to "Choisissez une méthode de création de compte.",
            "استخدم بريدًا إلكترونيًا صالحًا وكلمة مرور لا تقل عن 8 أحرف." to "Utilisez une adresse e-mail valide et un mot de passe d’au moins 8 caractères.",
            "أدخل بيانات حسابك المسجّل." to "Saisissez les informations de votre compte enregistré.",
            "أدخل بريدًا صحيحًا وكلمة مرور لا تقل عن 8 أحرف." to "Saisissez une adresse e-mail valide et un mot de passe d’au moins 8 caractères.",
            "أدخل البريد الإلكتروني وكلمة المرور." to "Saisissez votre adresse e-mail et votre mot de passe.",
            "تم إنشاء الحساب. افتح رسالة تأكيد البريد ثم سجّل الدخول." to "Compte créé. Ouvrez l’e-mail de confirmation puis connectez-vous.",
            "تعذر إكمال العملية. تحقق من البيانات والاتصال." to "Impossible de terminer l’opération. Vérifiez vos informations et votre connexion.",
            "جارٍ إنشاء الحساب..." to "Création du compte...", "جارٍ تسجيل الدخول..." to "Connexion en cours...",
            "أدخل بريدك الإلكتروني لاستعادة كلمة المرور." to "Saisissez votre adresse e-mail pour réinitialiser votre mot de passe.",
            "تعذر إرسال طلب الاستعادة." to "Impossible d’envoyer la demande de réinitialisation.",
            "أدخل رقم WhatsApp بصيغته الدولية، وسنرسل رمز تحقق لمرة واحدة." to "Saisissez votre numéro WhatsApp au format international pour recevoir un code de vérification à usage unique.",
            "رقم الهاتف الدولي، مثال +905XXXXXXXXX" to "Numéro international, ex. +905XXXXXXXXX",
            "رمز التحقق المكوّن من 6 أرقام" to "Code de vérification à 6 chiffres",
            "تم طلب إرسال الرمز. أدخل الرمز الذي وصلك عبر WhatsApp." to "Code demandé. Saisissez le code reçu sur WhatsApp.",
            "تعذر إرسال رمز WhatsApp. تحقق من إعداد الخدمة." to "Impossible d’envoyer le code WhatsApp. Vérifiez la configuration du service.",
            "أدخل رمز التحقق كاملاً." to "Saisissez le code de vérification complet.",
            "رمز التحقق غير صحيح أو انتهت صلاحيته." to "Le code est incorrect ou a expiré.",
            "جارٍ إرسال الرمز..." to "Envoi du code...", "جارٍ التحقق..." to "Vérification...",
            "تحقق والدخول" to "Vérifier et se connecter", "إرسال رمز WhatsApp" to "Envoyer le code WhatsApp", "تغيير رقم الهاتف" to "Changer de numéro de téléphone",
            "خصوصيتك وأمانك مهمّان لنا" to "Votre confidentialité et votre sécurité sont importantes",
            "نحترم خصوصيتك؛ لا نصل إلى صورك أو ملفاتك أو جهات اتصالك. وتُستخدم معلومات حسابك لتقديم خدمات الملكي فقط." to "Nous respectons votre vie privée : nous n’accédons pas à vos photos, fichiers ou contacts. Vos informations de compte servent uniquement au service Almalaki.",
            "طريقة استلام الطلب" to "Mode de réception de la commande", "استلام طلبك من المتجر" to "Retirer votre commande en boutique",
            "يصلك الطلب إلى عنوانك" to "Votre commande est livrée à votre adresse", "عند الاستلام أو داخل المتجر" to "À la livraison ou en boutique",
            "الدفع الإلكتروني قريباً، يمكنك إكمال طلبك بالدفع النقدي حالياً." to "Le paiement en ligne arrive bientôt. Vous pouvez terminer votre commande en espèces pour le moment.",
            "الإجمالي المطلوب" to "Total à payer", "أكمل بيانات طلبك الملكي" to "Complétez les détails de votre commande",
            "رقم الهاتف (اختياري)" to "Téléphone (facultatif)", "لا توجد حجوزات حالياً." to "Aucune réservation pour le moment.",
            "تعذر تحميل الحجوزات." to "Impossible de charger les réservations.", "تطبيق" to "Appliquer",
            "إعدادات الملكي" to "Paramètres Almalaki", "الأخبار والإشعارات" to "Actualités et notifications",
            "تظهر رسائل وأخبار المتجر عبر الشريط الإخباري في الواجهة الرئيسية." to "Les messages et actualités de la boutique apparaissent dans le bandeau d’actualités de l’écran d’accueil.",
            "تطبيق الملكي" to "Application Almalaki", "واجهة العميل لعرض قائمة المتجر وإرسال الطلبات ومتابعة سجلها." to "Interface client pour consulter le menu de la boutique, passer des commandes et suivre leur historique.",
            "تعرف على البيانات التي يستخدمها التطبيق وكيفية التعامل معها" to "Découvrez les données utilisées par l’application et leur traitement",
            "المعلومات التي قد نستخدمها" to "Informations susceptibles d’être utilisées", "لماذا نستخدم بياناتك؟" to "Pourquoi utilisons-nous vos données ?",
            "مشاركة المعلومات" to "Partage des informations", "حماية بياناتك والتحكم بها" to "Protection et contrôle de vos données",
            "الاستفسارات والخصوصية" to "Questions et confidentialité", "إرسال رسالة إلى فريق تطبيق الملكي" to "Envoyer un message à l’équipe Almalaki",
            "حسناً" to "D’accord", "خط النظام" to "Police du système",
            "اختر الخط الذي تريد استخدامه كخط افتراضي للتطبيق. " to "Choisissez la police à utiliser par défaut dans l’application.",
            "يمكن إضافة خطوط جديدة لاحقًا إلى النظام." to "De nouvelles polices pourront être ajoutées ultérieurement.",
            "سيتم حفظ اختيارك على الجهاز." to "Votre choix sera enregistré sur cet appareil.",
            "أهلاً بكم في المتجر" to "Bienvenue dans la boutique", "إدارة حسابك وتفضيلات التطبيق" to "Gérez votre compte et vos préférences",
            "الحساب والإدارة" to "Compte et gestion", "دخول المالك" to "Connexion du propriétaire",
            "إدارة المتجر والمنتجات والطلبات" to "Gérer la boutique, les produits et les commandes", "الخطوط ومشاركة التطبيق" to "Polices et partage de l’application",
            "طعمٌ يستحقُ التجربة" to "Une saveur qui mérite d’être découverte", "احجز طاولة" to "Réserver une table",
            "مطاعمي المرتبطة" to "Mes boutiques associées",
            "اختر متجرًا لعرض قائمته، أو أدخل رمزًا دائمًا لربط متجر جديد." to "Choisissez une boutique pour voir son menu ou saisissez un code permanent pour en associer une nouvelle.",
            "رمز المتجر، مثل ROYAL-…" to "Code de boutique, ex. ROYAL-…", "نجاح" to "Succès",
            "اختر المتجر الحالي" to "Choisir la boutique actuelle", "المتجر المعروض الآن" to "Boutique actuellement affichée",
            "هذه معاينة فقط؛ اضغط تطبيق لحفظها لحسابك." to "Ceci est un aperçu ; appuyez sur Appliquer pour l’enregistrer sur votre compte.",
            "تعذر حفظ الصورة المختارة." to "Impossible d’enregistrer l’image sélectionnée.",
            "معاينة الخلفية الشخصية" to "Aperçu de l’arrière-plan personnel", "الخلفية الجاهزة المختارة" to "Arrière-plan prédéfini sélectionné",
            "ستعود إلى مظهر المتجر عند الضغط على تطبيق." to "L’apparence de la boutique sera restaurée lorsque vous appuierez sur Appliquer.",
            "الملكية" to "Royal", "ملمس فاخر" to "Texture luxueuse", "بنر ملكي" to "Bannière royale", "علوي" to "Haut",
            "ذهبي" to "Doré", "فيروزي" to "Turquoise", "أخضر" to "Vert", "أزرق" to "Bleu", "بنفسجي" to "Violet", "أحمر" to "Rouge", "أبيض" to "Blanc",
            "💾  حفظ الخطوط" to "💾  Enregistrer les polices", "إنشاء الحساب" to "Créer un compte", "التواصل مع المطوّر" to "Contacter le développeur",
            "سيظهر البريد هنا بعد إضافته من قسم المطوّر" to "L’adresse e-mail apparaîtra ici une fois ajoutée par le développeur.",
            "لم يضف المطوّر عنوان Gmail بعد. يمكن إضافته أو تغييره لاحقاً من قسم المطوّر." to "Le développeur n’a pas encore ajouté d’adresse Gmail. Elle pourra être ajoutée ou modifiée ultérieurement dans la section développeur.",
            "رسالة إلى مطوّر تطبيق الملكي" to "Message au développeur de l’application Almalaki",
            "تعذر فتح تطبيق البريد على هذا الجهاز. تأكد من وجود تطبيق بريد مثبت." to "Impossible d’ouvrir l’application de messagerie sur cet appareil. Vérifiez qu’une application de messagerie est installée.",
            "الملكي — تجربة تسوّق وطلب أكثر سهولة" to "Almalaki — une expérience d’achat et de commande simplifiée",
            "قد نعالج بيانات الحساب التي تقدمها مثل الاسم ورقم الهاتف والعنوان، وبيانات المتجر الذي تختاره، ومعلومات الطلبات والفواتير اللازمة لتقديم الخدمة." to "Nous pouvons traiter les informations de compte que vous fournissez, comme votre nom, votre téléphone et votre adresse, les informations de la boutique choisie ainsi que les données de commande et de facture nécessaires au service.",
            "نستخدمها لإنشاء الحساب وربطه بالمتجر، واستقبال الطلبات وتنفيذها ومتابعتها، وإظهار سجل الطلبات، وتقديم المساعدة عند الحاجة." to "Nous utilisons ces informations pour créer votre compte et l’associer à une boutique, recevoir et traiter les commandes, afficher leur historique et vous aider si nécessaire.",
            "تُشارك تفاصيل الطلب مع المتجر الذي اخترته بالقدر اللازم لتنفيذه. وقد تُعالج بعض البيانات عبر مزودي الخدمات التقنية اللازمة لتشغيل التطبيق. لا نبيع بيانات المستخدمين ولا نؤجرها." to "Les détails de la commande sont partagés avec la boutique choisie uniquement dans la mesure nécessaire à son traitement. Certains éléments peuvent être traités par les prestataires techniques indispensables au fonctionnement de l’application. Nous ne vendons ni ne louons les données des utilisateurs.",
            "نعمل على قصر استخدام البيانات على أغراض تشغيل التطبيق وتقديم الخدمة، ونتخذ إجراءات تقنية وتنظيمية مناسبة لحمايتها. يمكنك مراجعة معلومات حسابك وتحديث المتاح منها من داخل التطبيق. لا توجد وسيلة نقل أو تخزين إلكتروني تضمن الحماية المطلقة." to "Nous limitons l’utilisation des données au fonctionnement de l’application et à la fourniture du service, et prenons des mesures techniques et organisationnelles adaptées. Vous pouvez consulter et mettre à jour les informations disponibles dans l’application. Aucun moyen de transfert ou de stockage électronique ne garantit une sécurité absolue.",
            "للاستفسار عن الخصوصية أو طلب المساعدة، استخدم خيار «تواصل مع المطوّر» أسفل هذه الصفحة." to "Pour toute question sur la confidentialité ou pour obtenir de l’aide, utilisez l’option Contacter le développeur en bas de cette page.",
            "التواصل مع مطوّر الملكي" to "Contacter le développeur d’Almalaki", "سحر الشرق يبدأ من دمشق" to "La magie de l’Orient commence à Damas",
            "تعذر قراءة الصورة" to "Impossible de lire l’image"
        )
    )

    private val finalTranslations: Map<RoyalCustomerLanguage, Map<String, String>> = mapOf(
        RoyalCustomerLanguage.ENGLISH to mapOf(
            "أدخل رمز الربط الذي يعطيك إياه مالك المتجر لعرض منتجاته وأسعاره." to "Enter the linking code provided by the store owner to view products and prices.",
            "عرض المشتريات" to "View cart", "احفظ بياناتك لتسهيل تجهيز طلباتك القادمة." to "Save your details to make future orders easier.",
            "✓ داخل المحل" to "✓ In-store", "✓ توصيل" to "✓ Delivery", "الدخول إلى حسابي" to "Sign in to my account",
            "خط التطبيق" to "App font"
        ),
        RoyalCustomerLanguage.TURKISH to mapOf(
            "أدخل رمز الربط الذي يعطيك إياه مالك المتجر لعرض منتجاته وأسعاره." to "Ürünleri ve fiyatları görmek için mağaza sahibinin verdiği bağlantı kodunu girin.",
            "عرض المشتريات" to "Sepeti görüntüle", "احفظ بياناتك لتسهيل تجهيز طلباتك القادمة." to "Gelecek siparişlerinizi kolaylaştırmak için bilgilerinizi kaydedin.",
            "✓ داخل المحل" to "✓ Mağazada", "✓ توصيل" to "✓ Teslimat", "الدخول إلى حسابي" to "Hesabıma giriş yap",
            "خط التطبيق" to "Uygulama yazı tipi"
        ),
        RoyalCustomerLanguage.FRENCH to mapOf(
            "أدخل رمز الربط الذي يعطيك إياه مالك المتجر لعرض منتجاته وأسعاره." to "Saisissez le code fourni par le propriétaire de la boutique pour voir les produits et les prix.",
            "عرض المشتريات" to "Voir le panier", "احفظ بياناتك لتسهيل تجهيز طلباتك القادمة." to "Enregistrez vos informations pour faciliter vos prochaines commandes.",
            "✓ داخل المحل" to "✓ Sur place", "✓ توصيل" to "✓ Livraison", "الدخول إلى حسابي" to "Se connecter à mon compte",
            "خط التطبيق" to "Police de l’application"
        )
    )

    private val sharingAndResetTranslations: Map<RoyalCustomerLanguage, Map<String, String>> = mapOf(
        RoyalCustomerLanguage.ENGLISH to mapOf(
            "مشاركة تطبيق الملكي" to "Share Almalaki app",
            "امسح رمز QR للوصول إلى صفحة أحدث إصدار من التطبيق" to "Scan the QR code to open the latest app release page",
            "رمز QR لتنزيل تطبيق الملكي" to "QR code to download Almalaki",
            "تعذر إنشاء رمز QR" to "Could not create the QR code",
            "حمّل تطبيق الملكي من هنا:\\n" to "Download Almalaki here:\\n",
            "مشاركة التطبيق" to "Share app",
            "تم تغيير كلمة المرور" to "Password changed",
            "استعادة كلمة المرور" to "Reset password",
            "تم تغيير كلمة المرور بنجاح ✅" to "Password changed successfully ✅",
            "العودة إلى تسجيل الدخول" to "Return to sign in",
            "أدخل كلمة المرور الجديدة ثم أكدها." to "Enter your new password, then confirm it.",
            "كلمة المرور الجديدة" to "New password",
            "تأكيد كلمة المرور" to "Confirm password",
            "كلمة المرور يجب أن تكون 6 أحرف أو أكثر." to "Password must be at least 6 characters.",
            "كلمتا المرور غير متطابقتين." to "The passwords do not match.",
            "انتهت صلاحية رابط الاستعادة. اطلب رابطًا جديدًا." to "The reset link has expired. Request a new link.",
            "تعذر تغيير كلمة المرور." to "Could not change the password.",
            "جاري تغيير كلمة المرور..." to "Changing password...",
            "تغيير كلمة المرور 🔐" to "Change password 🔐"
        ),
        RoyalCustomerLanguage.TURKISH to mapOf(
            "مشاركة تطبيق الملكي" to "Almalaki uygulamasını paylaş",
            "امسح رمز QR للوصول إلى صفحة أحدث إصدار من التطبيق" to "En son uygulama sürümü sayfasını açmak için QR kodunu tarayın",
            "رمز QR لتنزيل تطبيق الملكي" to "Almalaki uygulamasını indirmek için QR kodu",
            "تعذر إنشاء رمز QR" to "QR kodu oluşturulamadı",
            "حمّل تطبيق الملكي من هنا:\\n" to "Almalaki uygulamasını buradan indirin:\\n",
            "مشاركة التطبيق" to "Uygulamayı paylaş",
            "تم تغيير كلمة المرور" to "Şifre değiştirildi",
            "استعادة كلمة المرور" to "Şifreyi sıfırla",
            "تم تغيير كلمة المرور بنجاح ✅" to "Şifre başarıyla değiştirildi ✅",
            "العودة إلى تسجيل الدخول" to "Giriş ekranına dön",
            "أدخل كلمة المرور الجديدة ثم أكدها." to "Yeni şifrenizi girin ve onaylayın.",
            "كلمة المرور الجديدة" to "Yeni şifre",
            "تأكيد كلمة المرور" to "Şifreyi onayla",
            "كلمة المرور يجب أن تكون 6 أحرف أو أكثر." to "Şifre en az 6 karakter olmalıdır.",
            "كلمتا المرور غير متطابقتين." to "Şifreler eşleşmiyor.",
            "انتهت صلاحية رابط الاستعادة. اطلب رابطًا جديدًا." to "Şifre sıfırlama bağlantısının süresi doldu. Yeni bir bağlantı isteyin.",
            "تعذر تغيير كلمة المرور." to "Şifre değiştirilemedi.",
            "جاري تغيير كلمة المرور..." to "Şifre değiştiriliyor...",
            "تغيير كلمة المرور 🔐" to "Şifreyi değiştir 🔐"
        ),
        RoyalCustomerLanguage.FRENCH to mapOf(
            "مشاركة تطبيق الملكي" to "Partager l’application Almalaki",
            "امسح رمز QR للوصول إلى صفحة أحدث إصدار من التطبيق" to "Scannez le QR code pour ouvrir la page de la dernière version de l’application",
            "رمز QR لتنزيل تطبيق الملكي" to "QR code pour télécharger Almalaki",
            "تعذر إنشاء رمز QR" to "Impossible de créer le QR code",
            "حمّل تطبيق الملكي من هنا:\\n" to "Téléchargez Almalaki ici :\\n",
            "مشاركة التطبيق" to "Partager l’application",
            "تم تغيير كلمة المرور" to "Mot de passe modifié",
            "استعادة كلمة المرور" to "Réinitialiser le mot de passe",
            "تم تغيير كلمة المرور بنجاح ✅" to "Mot de passe modifié avec succès ✅",
            "العودة إلى تسجيل الدخول" to "Retour à la connexion",
            "أدخل كلمة المرور الجديدة ثم أكدها." to "Saisissez votre nouveau mot de passe puis confirmez-le.",
            "كلمة المرور الجديدة" to "Nouveau mot de passe",
            "تأكيد كلمة المرور" to "Confirmer le mot de passe",
            "كلمة المرور يجب أن تكون 6 أحرف أو أكثر." to "Le mot de passe doit comporter au moins 6 caractères.",
            "كلمتا المرور غير متطابقتين." to "Les mots de passe ne correspondent pas.",
            "انتهت صلاحية رابط الاستعادة. اطلب رابطًا جديدًا." to "Le lien de réinitialisation a expiré. Demandez un nouveau lien.",
            "تعذر تغيير كلمة المرور." to "Impossible de modifier le mot de passe.",
            "جاري تغيير كلمة المرور..." to "Modification du mot de passe...",
            "تغيير كلمة المرور 🔐" to "Modifier le mot de passe 🔐"
        )
    )

}

/** Drop-in customer-only Text wrapper. Unmapped user/store content is deliberately preserved. */
@Composable
fun RoyalCustomerText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    style: TextStyle? = null
) {
    val language by RoyalCustomerLocalization.language.collectAsState()
    Text(
        text = RoyalCustomerLocalization.translate(text, language),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        style = style ?: LocalTextStyle.current
    )
}

@Composable
fun RoyalCustomerLanguageSection(customerId: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val selected by RoyalCustomerLocalization.language.collectAsState()
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        RoyalCustomerText("لغة التطبيق", fontWeight = FontWeight.Bold)
        RoyalCustomerText("اختر لغة واجهة العميل. يُحفظ اختيارك لحسابك فقط.")
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
        ) {
            RoyalCustomerLanguage.entries.forEach { language ->
                androidx.compose.material3.OutlinedButton(
                    onClick = { RoyalCustomerLocalization.set(context, customerId, language) },
                    modifier = Modifier.weight(1f)
                ) {
                    RoyalCustomerText(
                        if (selected == language) "✓ ${language.nativeName}" else language.nativeName,
                        fontWeight = if (selected == language) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
