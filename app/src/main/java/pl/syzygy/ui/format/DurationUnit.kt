package pl.syzygy.ui.format

/** Unit used to type durations in forms. Durations are always stored in minutes. */
enum class DurationUnit(val minutes: Long) {
    MINUTES(1),
    HOURS(60),
    DAYS(24 * 60),
    ;

    companion object {
        /** The largest unit that shows [minutes] as a whole number (0 shows in days). */
        fun bestFor(minutes: Long): DurationUnit = when {
            minutes % DAYS.minutes == 0L -> DAYS
            minutes % HOURS.minutes == 0L -> HOURS
            else -> MINUTES
        }
    }
}

/** An amount typed by the user in a unit. Not a number or negative = invalid. */
data class DurationInput(val amount: String, val unit: DurationUnit) {
    /** Minutes, or null when [amount] is not a whole number >= 0. */
    val minutes: Long?
        get() = amount.trim().toLongOrNull()?.takeIf { it >= 0 }
            ?.let { runCatching { Math.multiplyExact(it, unit.minutes) }.getOrNull() }

    companion object {
        fun of(minutes: Long): DurationInput {
            val unit = DurationUnit.bestFor(minutes)
            return DurationInput((minutes / unit.minutes).toString(), unit)
        }
    }
}
