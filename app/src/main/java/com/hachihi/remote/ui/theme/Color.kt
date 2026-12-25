package com.hachihi.remote.ui.theme

import androidx.compose.ui.graphics.Color

// Soft Pastel / Cozy Home Palette (Strictly warm, zero tech dark mode)
val CozyWarmCream = Color(0xFFFFF9F0)       // Nền chính (Background)
val CozyMilkWhite = Color(0xFFFFFFFF)       // Thẻ nội dung (Surface/Card)
val CozyCreamSurface = Color(0xFFFFF2E2)    // Nền phụ ấm nhẹ (SurfaceVariant)
val CozyOutline = Color(0xFFF0E3D3)         // Viền mềm mại

val WarmApricot = Color(0xFFFF9F68)         // Màu chính (Primary)
val WarmApricotSoft = Color(0xFFFFE5D4)     // Container cam đào nhạt
val WarmApricotPressed = Color(0xFFF38B50)

val SageGreen = Color(0xFF7BC47F)           // Đang trong giờ xem (Secondary)
val SageGreenSoft = Color(0xFFE3F5E4)       // Container xanh bơ dịu

val SoftHoney = Color(0xFFFFD166)           // Sắp hết giờ < 5 phút (Warning)
val SoftHoneySoft = Color(0xFFFFF3CC)       // Badge vàng mật ong nhạt
val SoftHoneyText = Color(0xFF6B4E00)

val SoftIndigo = Color(0xFF7A86CB)          // Hết giờ / TV đi ngủ
val SoftIndigoTop = Color(0xFF8C97D6)       // Đỉnh bầu trời sao
val SoftIndigoMid = Color(0xFFC8C5E4)       // Giữa hoàng hôn pastel
val SoftIndigoSoft = Color(0xFFE9ECFA)      // Container tím nhạt dịu

val TextEspresso = Color(0xFF3D352E)        // Chữ chính (thay đen tuyền)
val TextTaupe = Color(0xFF8C7E75)           // Chữ phụ

// Compatibility aliases mapped to warm pastel tones so existing files compile seamlessly
val DayPrimary = WarmApricot
val DayOnPrimary = TextEspresso
val DayPrimaryContainer = WarmApricotSoft
val DayOnPrimaryContainer = TextEspresso
val DayBackground = CozyWarmCream
val DaySurface = CozyMilkWhite
val DaySurfaceVariant = CozyCreamSurface
val DayOnSurface = TextEspresso
val DayOnSurfaceVariant = TextTaupe
val DayOutline = CozyOutline
val DaySecondary = SageGreen
val DaySecondaryContainer = SageGreenSoft
val DayOnSecondaryContainer = Color(0xFF235227)
val DayTertiary = SoftIndigo
val DayTertiaryContainer = SoftIndigoSoft
val DayOnTertiaryContainer = Color(0xFF2B3469)
val DaySurfaceContainer = Color(0xFFFFF5E8)

// Cozy warm aliases for helper components
val WarmYellow = SoftHoney
val WarmYellowSoft = SoftHoneySoft
val WarmPeach = WarmApricot
val WarmCoral = Color(0xFFE87A64)
val WarmSage = SageGreen
val WarmSky = SoftIndigo
val BedtimeTwilightTop = SoftIndigoTop
val BedtimeTwilightBottom = SoftIndigoMid

// Legacy semantic tokens (for untouched drivers / legacy screens)
val StatusConnected = Color(0xFF5FA864)
val StatusConnecting = Color(0xFFD99B26)
val StatusPairing = Color(0xFFE07A3D)
val StatusError = Color(0xFFD16052)
val StatusCast = SoftIndigo
val StatusUnknown = TextTaupe
val StatusGoodBg = SageGreenSoft
val StatusGoodText = Color(0xFF235227)
val StatusBadBg = Color(0xFFFCE2DE)
val StatusBadText = Color(0xFF8C3128)
val StarGold = SoftHoney

val RemoteBlackBodyTop = Color(0xFF4A4038)
val RemoteBlackBodyBottom = Color(0xFF3D352E)
val RemoteBlackBorderLight = Color(0xFF695B50)
val RemoteBlackBorderDark = Color(0xFF5B4E44)
val RemoteBlackButton = Color(0xFF5C5046)
val RemoteBlackButtonBorder = Color(0xFF736459)
val RemoteBlackRing = Color(0xFF52473E)
val RemoteBlackRingBorder = Color(0xFF6D5E53)
val RemoteBlackOk = Color(0xFF6E5E52)
val RemoteBlackOkBorder = Color(0xFF8C7E75)
val RemoteBlackRocker = Color(0xFF52473E)
val RemoteBlackRockerBorder = Color(0xFF6D5E53)
val RemoteBlackPower = WarmCoral
val RemoteActiveAccent = WarmApricot

val RemoteGreyBodyTop = Color(0xFFD9CCC0)
val RemoteGreyBodyBottom = Color(0xFFC7B8AA)
val RemoteGreyButton = TextEspresso
val RemoteGreyRing = CozyWarmCream
val RemoteGreyRingIcon = TextEspresso
val RemoteGreyOk = TextEspresso
val RemoteGreyRocker = Color(0xFF52473E)
val RemoteGreyPower = WarmCoral

val TclRed = WarmCoral
val TclGreen = SageGreen
val TclYellow = SoftHoney
val TclBlue = SoftIndigo
