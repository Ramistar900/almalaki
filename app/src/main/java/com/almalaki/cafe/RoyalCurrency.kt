package com.almalaki.cafe

import android.content.Context
import java.util.Locale

/** عملة مدعومة للعرض والتحويل. */
data class RoyalCurrency(
    val code: String,
    val arabicName: String,
    val symbol: String,
    val decimals: Int,
    /** الرمز قبل المبلغ (مثل $ و€) أو بعده (مثل ل.س). */
    val symbolBeforeAmount: Boolean = false
)

/**
 * نظام العملات المتعددة:
 * - الأسعار المحفوظة بعملة الأساس التي يحددها المالك (currencyLabel يتبعها).
 * - المالك يحدد أسعار الصرف يدوياً: كم وحدة من كل عملة تساوي وحدة واحدة من عملة الأساس.
 * - الزبون يختار عملة العرض من السلة، ويُحفظ الاختيار على جهازه.
 * - الطلب يبقى بعملة الأساس، والتحويل للعرض فقط.
 */
object RoyalCurrencyManager {

    /** عملات المتاجر حسب بلد المالك. عملة المتجر هي عملة أسعار منتجاته. */
    val all: List<RoyalCurrency> = listOf(
        RoyalCurrency("SYP", "الليرة السورية (سوريا)", "ل.س", 0),
        RoyalCurrency("TRY", "الليرة التركية (تركيا)", "ل.ت", 0),
        RoyalCurrency("SAR", "الريال السعودي (السعودية)", "ر.س", 2),
        RoyalCurrency("AED", "الدرهم الإماراتي (الإمارات)", "د.إ", 2),
        RoyalCurrency("QAR", "الريال القطري (قطر)", "ر.ق", 2),
        RoyalCurrency("KWD", "الدينار الكويتي (الكويت)", "د.ك", 2),
        RoyalCurrency("EGP", "الجنيه المصري (مصر)", "ج.م", 0),
        RoyalCurrency("JOD", "الدينار الأردني (الأردن)", "د.أ", 2),
        RoyalCurrency("IQD", "الدينار العراقي (العراق)", "د.ع", 0),
        RoyalCurrency("LBP", "الليرة اللبنانية (لبنان)", "ل.ل", 0),
        RoyalCurrency("USD", "الدولار الأمريكي", "$", 2, symbolBeforeAmount = true),
        RoyalCurrency("EUR", "اليورو", "€", 2, symbolBeforeAmount = true),
        RoyalCurrency("GBP", "الجنيه الإسترليني", "£", 2, symbolBeforeAmount = true)
    )

    private const val PREFS_NAME = "royal_currency"
    private const val KEY_DISPLAY = "display_code"

    fun fromCode(code: String): RoyalCurrency =
        all.firstOrNull { it.code == code } ?: all.first()

    /** كم وحدة من العملة تساوي وحدة واحدة من الأساس، أو null إذا لم يُحدد سعر الصرف. */
    fun unitsPerBase(currency: RoyalCurrency, base: RoyalCurrency, rates: Map<String, Double>): Double? {
        if (currency.code == base.code) return 1.0
        return rates[currency.code]?.takeIf { it > 0.0 }
    }

    /** العملات التي يمكن عرضها: الأساس دائماً، وغيره إذا حُدد له سعر صرف. */
    fun availableCurrencies(base: RoyalCurrency, rates: Map<String, Double>): List<RoyalCurrency> =
        all.filter { unitsPerBase(it, base, rates) != null }

    /** تحويل مبلغ من عملة الأساس إلى عملة العرض. null إذا لم يتوفر سعر الصرف. */
    fun convertFromBase(amount: Double, base: RoyalCurrency, target: RoyalCurrency, rates: Map<String, Double>): Double? {
        val units = unitsPerBase(target, base, rates) ?: return null
        return amount * units
    }

    /** تنسيق المبلغ مع رمز العملة في موضعه الصحيح؛ بدون كسور للعملات التي لا تستعملها. */
    fun format(amount: Double, currency: RoyalCurrency): String {
        val safe = if (amount < 0.0) 0.0 else amount
        val number = String.format(Locale.US, "%,.${currency.decimals}f", safe)
        return if (currency.symbolBeforeAmount) "${currency.symbol}$number" else "$number ${currency.symbol}"
    }

    fun activeCode(context: Context): String =
        prefs(context).getString(KEY_DISPLAY, "SYP") ?: "SYP"

    fun setActiveCode(context: Context, code: String) {
        prefs(context).edit().putString(KEY_DISPLAY, code).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

/** العملة التي يعرض بها الزبون الأسعار: اختياره المحفوظ إن كانت متاحة، وإلا عملة الأساس. */
fun RoyalCurrencyManager.displayCurrency(context: Context, settings: RoyalAppearanceSettings): RoyalCurrency {
    val base = fromCode(settings.baseCurrencyCode)
    return availableCurrencies(base, settings.currencyRates)
        .firstOrNull { it.code == activeCode(context) } ?: base
}

/** تنسيق مبلغ محفوظ بعملة الأساس بالعملة المعروضة للزبون. */
fun RoyalCurrencyManager.formatForDisplay(context: Context, settings: RoyalAppearanceSettings, amountInBase: Double): String {
    val base = fromCode(settings.baseCurrencyCode)
    val target = displayCurrency(context, settings)
    val converted = convertFromBase(amountInBase, base, target, settings.currencyRates) ?: amountInBase
    return format(converted, target)
}
