package pl.syzygy.domain.search

import pl.syzygy.domain.model.TimeInterval
import java.time.LocalDate
import java.time.LocalDateTime

/** The moment picked on the search screen: now (default), one day or a range of days. */
sealed interface SearchTime {

    /** The searched range, local time, end exclusive. */
    fun range(now: LocalDateTime): TimeInterval

    /** "Now" = the current minute [now, now + 1 min). */
    data object Now : SearchTime {
        override fun range(now: LocalDateTime) = TimeInterval(now, now.plusMinutes(1))
    }

    /** One given minute, e.g. the start of an overlap from a notification. */
    data class Moment(val at: LocalDateTime) : SearchTime {
        override fun range(now: LocalDateTime) = TimeInterval(at, at.plusMinutes(1))
    }

    /** The whole local day. */
    data class Day(val date: LocalDate) : SearchTime {
        override fun range(now: LocalDateTime): TimeInterval {
            val (from, to) = PhaseSearch.dayRange(date)
            return TimeInterval(from, to)
        }
    }

    /** Days [first] to [last], both included. Swapped if given in reverse order. */
    data class Range(val first: LocalDate, val last: LocalDate) : SearchTime {
        override fun range(now: LocalDateTime): TimeInterval {
            val start = minOf(first, last)
            val end = maxOf(first, last)
            return TimeInterval(start.atStartOfDay(), end.plusDays(1).atStartOfDay())
        }
    }
}
