package com.almalaki.cafe

import android.content.Context

/*
 * ينشر إعدادات الواجهة (التصنيفات المخفية، إظهار الشارات) للزبائن بعد حفظها محلياً.
 */
fun publishOwnerAppearance(
    context: Context,
    accessToken: String,
    restaurantId: String,
    appearance: RoyalAppearanceSettings
): Boolean = publishRoyalRestaurantBranding(
    context = context,
    accessToken = accessToken,
    restaurantId = restaurantId,
    newsText = loadRoyalInterfaceSettings(context, restaurantId).newsText,
    textLogoConfig = RoyalTextLogoSettings.load(context, restaurantId),
    appearanceSettings = appearance
)
