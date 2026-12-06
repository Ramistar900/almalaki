package com.almalaki.cafe

import android.content.Context
import androidx.compose.material3.Text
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
        val translated = translations[language]?.get(source)
        if (translated != null) return translated
        // Keep customer-entered content, product names and store branding intact.
        return source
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
    style: TextStyle = TextStyle.Default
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
        style = style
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
