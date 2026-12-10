package pl.syzygy.ui.phases

/**
 * Colors and icons to choose from in the phase editor.
 * Icons are emoji: they need no image files and look the same in the app, notifications and the calendar.
 */
object PhaseStyle {
    val colors: List<Int> = listOf(
        0xFFE57373, 0xFFF06292, 0xFFBA68C8, 0xFF9575CD,
        0xFF7986CB, 0xFF64B5F6, 0xFF4DD0E1, 0xFF4DB6AC,
        0xFF81C784, 0xFFAED581, 0xFFFFD54F, 0xFFFFB74D,
        0xFFA1887F, 0xFF90A4AE,
    ).map { it.toInt() }

    val icons: List<String> = listOf(
        "🌑", "🌓", "🌕", "🌗", "☀️", "🌙", "⭐", "🔥",
        "💧", "🌱", "🍂", "❄️", "⚡", "🌊", "🎯", "💪",
        "😴", "🧘", "📚", "💼", "❤️", "🌸", "🏃", "🎉",
    )
}
