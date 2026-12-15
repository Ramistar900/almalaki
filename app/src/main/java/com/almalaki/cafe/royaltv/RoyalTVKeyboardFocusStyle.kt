package com.almalaki.cafe.royaltv

import androidx.compose.ui.graphics.Color

data class RoyalTVKeyboardFocusStyle(
    val backgroundColor: Color,
    val borderColor: Color,
    val textColor: Color,
    val borderWidth: Float,
    val elevation: Float
)

object RoyalTVKeyboardFocusStyleProvider {

    private val normalBackground =
        Color(0xFFFFFFFF)

    private val focusedBackground =
        Color(0xFF13805F)

    private val normalBorder =
        Color(0xFF13805F)

    private val focusedBorder =
        Color(0xFF0E6B4F)

    private val normalText =
        Color(0xFF1F2A24)

    private val focusedText =
        Color(0xFFF7F4EC)

    fun normal():
        RoyalTVKeyboardFocusStyle {

        return RoyalTVKeyboardFocusStyle(
            backgroundColor =
                normalBackground,
            borderColor =
                normalBorder,
            textColor =
                normalText,
            borderWidth = 1f,
            elevation = 0f
        )
    }

    fun focused():
        RoyalTVKeyboardFocusStyle {

        return RoyalTVKeyboardFocusStyle(
            backgroundColor =
                focusedBackground,
            borderColor =
                focusedBorder,
            textColor =
                focusedText,
            borderWidth = 3f,
            elevation = 8f
        )
    }
}
