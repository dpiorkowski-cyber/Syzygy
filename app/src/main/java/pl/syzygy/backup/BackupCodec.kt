package pl.syzygy.backup

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.syzygy.domain.model.CalendarUnit
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.Segment
import pl.syzygy.domain.model.TimeType
import java.time.LocalDateTime

/** Phases and cycles read from or written to a backup file. */
data class BackupContent(
    val phases: List<Phase>,
    val cycles: List<Cycle>,
    val combinations: List<Combination> = emptyList(),
)

/** Why a file cannot be imported. */
class BackupException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason { INVALID, NEWER_VERSION }
}

/**
 * JSON backup (SPEC.md "Kopie i przenoszenie danych"): schema version, phases, cycles and segments with UUIDs.
 * Field names are stable: changing them needs a new [SCHEMA_VERSION] and a migration of old files.
 */
object BackupCodec {

    /** 1: phases, cycles, segments. 2: + combinations (files of version 1 still import). */
    const val SCHEMA_VERSION = 2

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(content: BackupContent): String = json.encodeToString(
        BackupFile.serializer(),
        BackupFile(
            schemaVersion = SCHEMA_VERSION,
            phases = content.phases.map { it.toDto() },
            cycles = content.cycles.map { it.toDto() },
            combinations = content.combinations.map { it.toDto() },
        ),
    )

    /** @throws BackupException when the text is not a Syzygy backup or comes from a newer app version. */
    fun decode(text: String): BackupContent {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: SerializationException) {
            throw BackupException(BackupException.Reason.INVALID, e)
        } catch (e: IllegalArgumentException) {
            throw BackupException(BackupException.Reason.INVALID, e)
        }
        if (file.schemaVersion > SCHEMA_VERSION) throw BackupException(BackupException.Reason.NEWER_VERSION)
        val content = try {
            BackupContent(
                file.phases.map { it.toDomain() },
                file.cycles.map { it.toDomain() },
                file.combinations.map { it.toDomain() },
            )
        } catch (e: IllegalArgumentException) {
            throw BackupException(BackupException.Reason.INVALID, e)
        } catch (e: java.time.format.DateTimeParseException) {
            throw BackupException(BackupException.Reason.INVALID, e)
        }
        validate(content)
        return content
    }

    private fun validate(content: BackupContent) {
        val phaseIds = content.phases.map { it.id }
        val segmentIds = content.cycles.flatMap { cycle -> cycle.segments.map { it.id } }
        val cycleIds = content.cycles.mapTo(hashSetOf()) { it.id }
        val ok = phaseIds.size == phaseIds.toSet().size &&
            content.cycles.map { it.id }.let { it.size == it.toSet().size } &&
            segmentIds.size == segmentIds.toSet().size &&
            content.cycles.all { cycle -> cycle.segments.all { it.phaseId in phaseIds } } &&
            content.combinations.map { it.id }.let { it.size == it.toSet().size } &&
            content.combinations.all { combination ->
                combination.conditions.all { it.cycleId in cycleIds && it.phaseId in phaseIds }
            }
        if (!ok) throw BackupException(BackupException.Reason.INVALID)
    }

    @Serializable
    private data class BackupFile(
        @SerialName("schemaVersion") val schemaVersion: Int,
        val phases: List<PhaseDto> = emptyList(),
        val cycles: List<CycleDto> = emptyList(),
        val combinations: List<CombinationDto> = emptyList(),
    )

    @Serializable
    private data class PhaseDto(
        val id: String,
        val name: String,
        val color: Int,
        val icon: String,
        val notifyOnEntry: Boolean = false,
        val notifyOnOverlap: Boolean = false,
        val overlapThreshold: Int = Phase.DEFAULT_OVERLAP_THRESHOLD,
        val leadTimeMin: Int = 0,
    )

    @Serializable
    private data class CycleDto(
        val id: String,
        val name: String,
        val timeType: String,
        val calendarUnit: String? = null,
        val lengthMin: Long? = null,
        /** ISO local date-time, e.g. "2026-12-10T08:00". */
        val start: String? = null,
        val notificationsEnabled: Boolean = true,
        val sortOrder: Int = 0,
        val archived: Boolean = false,
        val segments: List<SegmentDto> = emptyList(),
    )

    @Serializable
    private data class SegmentDto(
        val id: String,
        val phaseId: String,
        val durationMin: Long = 0,
        val allDay: Boolean = false,
        val fillsRest: Boolean = false,
    )

    @Serializable
    private data class CombinationDto(
        val id: String,
        val name: String,
        val notify: Boolean = false,
        val leadTimeMin: Int = 0,
        val conditions: List<ConditionDto> = emptyList(),
    )

    @Serializable
    private data class ConditionDto(val cycleId: String, val phaseId: String)

    private fun Combination.toDto() =
        CombinationDto(id, name, notify, leadTimeMin, conditions.map { ConditionDto(it.cycleId, it.phaseId) })

    private fun CombinationDto.toDomain() =
        Combination(id, name, conditions.map { CombinationCondition(it.cycleId, it.phaseId) }, notify, leadTimeMin)

    private fun Phase.toDto() =
        PhaseDto(id, name, color, icon, notifyOnEntry, notifyOnOverlap, overlapThreshold, leadTimeMin)

    private fun PhaseDto.toDomain() =
        Phase(id, name, color, icon, notifyOnEntry, notifyOnOverlap, overlapThreshold, leadTimeMin)

    private fun Cycle.toDto() = CycleDto(
        id = id,
        name = name,
        timeType = timeType.name,
        calendarUnit = calendarUnit?.name,
        lengthMin = lengthMin,
        start = start?.toString(),
        notificationsEnabled = notificationsEnabled,
        sortOrder = sortOrder,
        archived = archived,
        segments = segments.map { SegmentDto(it.id, it.phaseId, it.durationMin, it.allDay, it.fillsRest) },
    )

    private fun CycleDto.toDomain() = Cycle(
        id = id,
        name = name,
        timeType = TimeType.valueOf(timeType),
        segments = segments.map { Segment(it.id, it.phaseId, it.durationMin, it.allDay, it.fillsRest) },
        calendarUnit = calendarUnit?.let(CalendarUnit::valueOf),
        lengthMin = lengthMin,
        start = start?.let(LocalDateTime::parse),
        notificationsEnabled = notificationsEnabled,
        sortOrder = sortOrder,
        archived = archived,
    )
}
