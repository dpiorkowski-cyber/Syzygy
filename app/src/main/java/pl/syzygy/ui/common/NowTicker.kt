package pl.syzygy.ui.common

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import pl.syzygy.domain.time.localNow
import java.time.Clock
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Local "now" from the injected clock, emitted right away and then at the start of every minute. */
fun Clock.minuteTicker(): Flow<LocalDateTime> = flow {
    while (true) {
        val now = localNow()
        emit(now.truncatedTo(ChronoUnit.MINUTES))
        val untilNextMinute = ChronoUnit.MILLIS.between(now, now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1))
        delay(untilNextMinute.coerceIn(100, 60_000))
    }
}
