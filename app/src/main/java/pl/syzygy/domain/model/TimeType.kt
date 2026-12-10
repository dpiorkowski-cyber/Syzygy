package pl.syzygy.domain.model

/** How a cycle is anchored in time. */
enum class TimeType {
    /** Fixed length in minutes, counted from a start date. */
    FIXED,

    /** Aligned to a calendar period: week, month or year. */
    CALENDAR,
}
