package pl.syzygy.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.calendar
import pl.syzygy.domain.fixed
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

class BackupCodecTest {

    private val content = BackupContent(
        phases = listOf(
            phase("X").copy(name = "Szczyt", color = 0xFFE57373.toInt(), icon = "🌑", notifyOnEntry = true, leadTimeMin = 60),
            phase("O").copy(name = "Regeneracja", overlapThreshold = 3),
        ),
        cycles = listOf(
            fixed("F", at(2026, 12, 10, 8), DAY, seg("X", 2 * HOUR, id = "s1"), rest("O", id = "s2"), notificationsEnabled = false),
            calendar("C", CalendarUnit.MONTH, seg("X", 5 * DAY, allDay = true, id = "s3"), rest("O", allDay = true, id = "s4"))
                .copy(archived = true, sortOrder = 4),
        ),
        combinations = listOf(
            Combination("K", "Razem", listOf(CombinationCondition("F", "X"), CombinationCondition("C", "X")), true, 90),
        ),
    )

    @Test
    fun `the tester's sample data file is valid`() {
        // Tests run with app/ as the working directory.
        val text = java.io.File("../docs/tester/syzygy-dane-testowe.json").readText()
        val decoded = BackupCodec.decode(text)
        assertEquals(2, decoded.cycles.size)
        assertEquals(1, decoded.combinations.size)
        assertTrue(decoded.cycles.all { pl.syzygy.domain.validation.CycleValidator.validate(it).isEmpty() })
    }

    private fun expectFailure(reason: BackupException.Reason, text: String) {
        val error = runCatching { BackupCodec.decode(text) }.exceptionOrNull()
        assertTrue("expected $reason, got $error", error is BackupException && error.reason == reason)
    }

    @Test
    fun `round trip keeps everything`() {
        val text = BackupCodec.encode(content)
        assertTrue(text.contains("\"schemaVersion\": 2"))
        assertEquals(content, BackupCodec.decode(text))
    }

    @Test
    fun `file from version 1 without combinations still imports`() {
        val v1 = """
            {"schemaVersion": 1,
             "phases": [{"id": "X", "name": "Szczyt", "color": 1, "icon": "🌑"}],
             "cycles": [{"id": "F", "name": "Sen", "timeType": "FIXED", "lengthMin": 1440, "start": "2026-12-10T08:00",
                         "segments": [{"id": "s1", "phaseId": "X", "fillsRest": true}]}]}
        """.trimIndent()
        val decoded = BackupCodec.decode(v1)
        assertEquals(listOf("Sen"), decoded.cycles.map { it.name })
        assertEquals(emptyList<Combination>(), decoded.combinations)
    }

    @Test
    fun `combination with an unknown cycle is refused`() {
        val broken = content.copy(
            combinations = listOf(Combination("K", "K", listOf(CombinationCondition("nope", "X"), CombinationCondition("F", "X")))),
        )
        expectFailure(BackupException.Reason.INVALID, BackupCodec.encode(broken))
    }

    @Test
    fun `file from a newer version is refused`() {
        expectFailure(BackupException.Reason.NEWER_VERSION, """{"schemaVersion": 99, "phases": [], "cycles": []}""")
    }

    @Test
    fun `not a backup is refused`() {
        expectFailure(BackupException.Reason.INVALID, "hello")
        expectFailure(BackupException.Reason.INVALID, """{"something": 1}""")
        expectFailure(
            BackupException.Reason.INVALID,
            """{"schemaVersion": 1, "cycles": [{"id": "c", "name": "c", "timeType": "WEEKLY"}]}""",
        )
    }

    @Test
    fun `segment with an unknown phase is refused`() {
        val broken = content.copy(phases = content.phases.take(1))
        expectFailure(BackupException.Reason.INVALID, BackupCodec.encode(broken))
    }
}
