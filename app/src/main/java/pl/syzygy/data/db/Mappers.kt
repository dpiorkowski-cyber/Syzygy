package pl.syzygy.data.db

import pl.syzygy.data.db.entity.CombinationConditionEntity
import pl.syzygy.data.db.entity.CombinationEntity
import pl.syzygy.data.db.entity.CombinationWithConditions
import pl.syzygy.data.db.entity.CycleEntity
import pl.syzygy.data.db.entity.CycleWithSegments
import pl.syzygy.data.db.entity.PhaseEntity
import pl.syzygy.data.db.entity.SegmentEntity
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import pl.syzygy.domain.model.Cycle
import pl.syzygy.domain.model.Phase
import pl.syzygy.domain.model.Segment

/** Mapping between Room entities and domain models. Segment order is stored in `sort_order`. */

fun PhaseEntity.toDomain() = Phase(
    id = id,
    name = name,
    color = color,
    icon = icon,
    notifyOnEntry = notifyOnEntry,
    notifyOnOverlap = notifyOnOverlap,
    overlapThreshold = overlapThreshold,
    leadTimeMin = leadTimeMin,
)

fun Phase.toEntity() = PhaseEntity(
    id = id,
    name = name,
    color = color,
    icon = icon,
    notifyOnEntry = notifyOnEntry,
    notifyOnOverlap = notifyOnOverlap,
    overlapThreshold = overlapThreshold,
    leadTimeMin = leadTimeMin,
)

fun SegmentEntity.toDomain() = Segment(
    id = id,
    phaseId = phaseId,
    durationMin = durationMin,
    allDay = allDay,
    fillsRest = fillsRest,
)

fun CycleWithSegments.toDomain() = Cycle(
    id = cycle.id,
    name = cycle.name,
    timeType = cycle.timeType,
    segments = sortedSegments.map { it.toDomain() },
    calendarUnit = cycle.calendarUnit,
    lengthMin = cycle.lengthMin,
    start = cycle.start,
    notificationsEnabled = cycle.notificationsEnabled,
    sortOrder = cycle.sortOrder,
    archived = cycle.archived,
)

fun Cycle.toEntity() = CycleEntity(
    id = id,
    name = name,
    timeType = timeType,
    calendarUnit = calendarUnit,
    lengthMin = lengthMin,
    start = start,
    notificationsEnabled = notificationsEnabled,
    sortOrder = sortOrder,
    archived = archived,
)

fun Cycle.toSegmentEntities() = segments.mapIndexed { index, segment ->
    SegmentEntity(
        id = segment.id,
        cycleId = id,
        phaseId = segment.phaseId,
        sortOrder = index,
        durationMin = segment.durationMin,
        allDay = segment.allDay,
        fillsRest = segment.fillsRest,
    )
}

fun CombinationWithConditions.toDomain() = Combination(
    id = combination.id,
    name = combination.name,
    conditions = conditions.sortedBy { it.sortOrder }.map { CombinationCondition(it.cycleId, it.phaseId) },
    notify = combination.notify,
    leadTimeMin = combination.leadTimeMin,
)

fun Combination.toEntity() = CombinationEntity(id = id, name = name, notify = notify, leadTimeMin = leadTimeMin)

fun Combination.toConditionEntities() = conditions.mapIndexed { index, condition ->
    CombinationConditionEntity(combinationId = id, sortOrder = index, cycleId = condition.cycleId, phaseId = condition.phaseId)
}
