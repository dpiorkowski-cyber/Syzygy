package pl.syzygy.data.db

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.syzygy.data.db.entity.CycleWithSegments
import pl.syzygy.domain.DAY
import pl.syzygy.domain.HOUR
import pl.syzygy.domain.at
import pl.syzygy.domain.fixed
import pl.syzygy.domain.phase
import pl.syzygy.domain.rest
import pl.syzygy.domain.seg

class MappersTest {

    @Test
    fun `phase round trips through the entity`() {
        val original = phase("p", threshold = 3).copy(name = "Szczyt", color = 0xFF64B5F6.toInt(), icon = "🔥", leadTimeMin = 60)
        assertEquals(original, original.toEntity().toDomain())
    }

    @Test
    fun `cycle round trips and segment order comes from sort_order`() {
        val original = fixed("c", at(2026, 12, 1), DAY, seg("A", 2 * HOUR), rest("B"), seg("A", HOUR))
        val segments = original.toSegmentEntities()
        assertEquals(listOf(0, 1, 2), segments.map { it.sortOrder })

        // Room may return segments in any order.
        val fromDb = CycleWithSegments(original.toEntity(), segments.reversed())
        assertEquals(original, fromDb.toDomain())
    }
}
