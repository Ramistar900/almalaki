package com.almalaki.cafe

import android.content.Context
import java.util.Locale

/** عملة مدعومة للعرض والتحويل. */
data class RoyalCurrency(
    val code: String,
    val arabicName: String,
    val symbol: String,
    val decimals: Int
)

/**
 * نظام العملات المتعددة:
 * - الأسعار المحفوظة بعملة الأساس التي يحددها المالك (currencyLabel يتبعها).
 * - المالك يحدد أسعار الصرف يدوياً: كم وحدة من كل عملة تساوي وحدة واحدة من عملة الأساس.
 * - الزبون يختار عملة العرض من السلة، ويُحفظ الاختيار على جهازه.
 * - الطلب يبقى بعملة الأساس، والتحويل للعرض فقط.
 */
object RoyalCurrencyManager {

    val all: List<RoyalCurrency> = listOf(
        RoyalCurrency("SYP", "ليرة سورية", "ل.س", 0),
        RoyalCurrency("TRY", "ليرة تركية", "₺", 2),
        RoyalCurrency("USD", "دولار أمريكي", "$", 2),
        RoyalCurrency("EUR", "يورو", "€", 2)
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

    fun format(amount: Double, currency: RoyalCurrency): String =
        String.format(Locale.US, "%,.${currency.decimals}f %s", amount, currency.symbol)

    fun activeCode(context: Context): String =
        prefs(context).getString(KEY_DISPLAY, "SYP") ?: "SYP"

    fun setActiveCode(context: Context, code: String) {
        prefs(context).edit().putString(KEY_DISPLAY, code).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
