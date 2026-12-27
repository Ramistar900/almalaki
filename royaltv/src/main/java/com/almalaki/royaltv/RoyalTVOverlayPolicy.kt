package com.almalaki.royaltv

/** يحدد هل يجب أن تبقى الهوية العائمة ظاهرة حالياً (قسم التطبيقات مفتوح)، فلا تُوقفها دورة الاستئناف. */
object RoyalTVOverlayPolicy {
    @Volatile
    var appsSectionWantsOverlay: Boolean = false
}
