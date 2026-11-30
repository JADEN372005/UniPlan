package com.uniplan.app.ui.theme

import androidx.compose.ui.graphics.Color

// ─────────────────────────────────────────────────────────────
//  UniPlan × Tiimo-inspired palette
//  Nền kem ấm, chữ mực tím than, ô hoạt động pastel dịu.
// ─────────────────────────────────────────────────────────────

// Nền & bề mặt (Light)
val TiimoBackgroundLight = Color(0xFFF7F3EE)   // kem ấm
val TiimoSurfaceLight = Color(0xFFFFFFFF)
val TiimoSurfaceVariantLight = Color(0xFFF0EAE3)
val TiimoInk = Color(0xFF26233A)               // chữ chính – mực tím than
val TiimoInkSoft = Color(0xFF6E6A80)           // chữ phụ
val TiimoOutlineLight = Color(0xFFE4DDD5)

// Nền & bề mặt (Dark)
val TiimoBackgroundDark = Color(0xFF17151F)
val TiimoSurfaceDark = Color(0xFF221F2C)
val TiimoSurfaceVariantDark = Color(0xFF2E2A3A)
val TiimoInkDark = Color(0xFFF3EFFA)
val TiimoInkSoftDark = Color(0xFFB7B1C7)
val TiimoOutlineDark = Color(0xFF3B3648)

// Màu nhấn mặc định
val TiimoPrimary = Color(0xFFEF7A6A)   // Coral dịu
val TiimoSecondary = Color(0xFF4FB3A4) // Teal dịu
val TiimoTertiary = Color(0xFF9B87F5)  // Lavender

// ─── Pastel cho ô hoạt động / môn học / nhiệm vụ ───
// Các tông nhạt, độ bão hoà thấp – chữ mực đậm luôn đọc rõ trên nền này.
val PastelPeach = Color(0xFFFFD9C7)
val PastelButter = Color(0xFFFFECAE)
val PastelMint = Color(0xFFCDEFD9)
val PastelSky = Color(0xFFCFE3FF)
val PastelLilac = Color(0xFFE3D7FF)
val PastelRose = Color(0xFFFFD4E1)
val PastelSage = Color(0xFFDDE9C9)
val PastelSand = Color(0xFFEDDFCC)

val TiimoPastels = listOf(
    PastelPeach, PastelSky, PastelMint, PastelLilac,
    PastelButter, PastelRose, PastelSage, PastelSand
)

/** Màu chữ/icon luôn dùng trên ô pastel (cả light & dark mode). */
val OnPastel = Color(0xFF26233A)

// Giữ lại tên cũ để tương thích
val PastelRed = Color(0xFFFFC9C2)
val PastelPink = PastelRose
val PastelPurple = PastelLilac
val PastelIndigo = Color(0xFFD5DAFF)
val PastelBlue = PastelSky
val PastelCyan = Color(0xFFCDF1F4)
val PastelTeal = Color(0xFFC9EEE6)
val PastelGreen = PastelMint
val PastelYellow = PastelButter
val PastelOrange = Color(0xFFFFE0BE)
val PastelDeepOrange = PastelPeach
val PastelBrown = PastelSand

/**
 * Làm dịu một màu bất kỳ (vd: màu môn học người dùng chọn, thường rất đậm)
 * thành tông pastel bằng cách trộn với trắng.
 */
fun Color.toPastel(amount: Float = 0.62f): Color {
    val a = amount.coerceIn(0f, 1f)
    return Color(
        red = red + (1f - red) * a,
        green = green + (1f - green) * a,
        blue = blue + (1f - blue) * a,
        alpha = 1f
    )
}
