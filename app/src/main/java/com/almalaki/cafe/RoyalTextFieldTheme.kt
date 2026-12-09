package com.almalaki.cafe

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Shared colors for every editable field in Almalaki.
 * The selected tenant palette controls the fill, readable foreground,
 * outline, cursor, labels, placeholders and supporting icons.
 */
@Composable
fun royalOutlinedTextFieldColors(): TextFieldColors {
    val appearance = LocalRoyalAppearanceSettings.current
    val palette = ThemeLibrary.paletteById(appearance.paletteId)
    val fieldFill = palette.primary
    val fieldContent = palette.onPrimary
    val outline = Color(appearance.borderColor)
    val icon = palette.iconTint

    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = fieldContent,
        unfocusedTextColor = fieldContent,
        disabledTextColor = fieldContent.copy(alpha = 0.55f),
        errorTextColor = Color(0xFFB3261E),
        focusedContainerColor = fieldFill,
        unfocusedContainerColor = fieldFill,
        disabledContainerColor = fieldFill.copy(alpha = 0.65f),
        errorContainerColor = fieldFill,
        cursorColor = palette.accent,
        errorCursorColor = Color(0xFFB3261E),
        focusedBorderColor = outline,
        unfocusedBorderColor = outline.copy(alpha = 0.82f),
        disabledBorderColor = outline.copy(alpha = 0.45f),
        errorBorderColor = Color(0xFFB3261E),
        focusedLeadingIconColor = icon,
        unfocusedLeadingIconColor = icon,
        disabledLeadingIconColor = icon.copy(alpha = 0.45f),
        focusedTrailingIconColor = icon,
        unfocusedTrailingIconColor = icon,
        disabledTrailingIconColor = icon.copy(alpha = 0.45f),
        focusedLabelColor = fieldContent,
        unfocusedLabelColor = fieldContent.copy(alpha = 0.82f),
        disabledLabelColor = fieldContent.copy(alpha = 0.55f),
        errorLabelColor = Color(0xFFB3261E),
        focusedPlaceholderColor = fieldContent.copy(alpha = 0.72f),
        unfocusedPlaceholderColor = fieldContent.copy(alpha = 0.65f),
        disabledPlaceholderColor = fieldContent.copy(alpha = 0.4f),
        focusedSupportingTextColor = fieldContent.copy(alpha = 0.8f),
        unfocusedSupportingTextColor = fieldContent.copy(alpha = 0.75f),
        disabledSupportingTextColor = fieldContent.copy(alpha = 0.45f),
        errorSupportingTextColor = Color(0xFFB3261E)
    )
}
