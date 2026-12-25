package com.hachihi.remote.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.CrueltyFree
import androidx.compose.material.icons.rounded.EmojiNature
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.hachihi.remote.ui.theme.WarmApricot

/** Helpers for mapping preset kid avatars and pastel colors consistently across screens. */
object ChildAvatarUtils {
    data class AvatarOption(
        val id: String,
        val label: String,
        val icon: ImageVector
    )

    val avatarOptions: List<AvatarOption> = listOf(
        AvatarOption("bunny", "Thỏ", Icons.Rounded.CrueltyFree),
        AvatarOption("bear", "Gấu", Icons.Rounded.Pets),
        AvatarOption("cat", "Mèo", Icons.Rounded.Face),
        AvatarOption("chick", "Ong nhỏ", Icons.Rounded.EmojiNature),
        AvatarOption("fox", "Robot", Icons.Rounded.SmartToy),
        AvatarOption("panda", "Em bé", Icons.Rounded.ChildCare),
        AvatarOption("star", "Ngôi sao", Icons.Rounded.Star),
        AvatarOption("heart", "Trái tim", Icons.Rounded.Favorite)
    )

    fun iconFor(avatarId: String): ImageVector =
        avatarOptions.firstOrNull { it.id == avatarId }?.icon ?: Icons.Rounded.CrueltyFree

    fun labelFor(avatarId: String): String =
        avatarOptions.firstOrNull { it.id == avatarId }?.label ?: "Bé"

    fun parsePastelColor(hex: String): Color {
        return try {
            val clean = hex.trim().removePrefix("#")
            if (clean.length == 6) {
                Color(0xFF000000L or clean.toLong(16))
            } else {
                WarmApricot
            }
        } catch (_: Exception) {
            WarmApricot
        }
    }

    fun softBackgroundFor(hex: String): Color = parsePastelColor(hex).copy(alpha = 0.22f)

    fun colorName(hex: String): String = when (hex.uppercase()) {
        "#FF9F68" -> "Cam đào"
        "#7BC47F" -> "Xanh bơ"
        "#7A86CB" -> "Tím dịu"
        "#FFD166" -> "Vàng mật"
        "#F2A6B8" -> "Hồng phấn"
        "#78B7D0" -> "Xanh trời"
        else -> "Màu ấm"
    }
}
