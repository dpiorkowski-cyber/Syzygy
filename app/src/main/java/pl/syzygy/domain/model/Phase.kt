package pl.syzygy.domain.model

/** Phase from the shared catalog. Two cycles are "in the same phase" when their segments share [id]. */
data class Phase(
    val id: String,
    val name: String,
    /** ARGB color. */
    val color: Int,
    val icon: String,
    val notifyOnEntry: Boolean = false,
    val notifyOnOverlap: Boolean = false,
    /** Minimum number of cycles in this phase at the same time to count as an overlap. */
    val overlapThreshold: Int = DEFAULT_OVERLAP_THRESHOLD,
    /** Notification lead time in minutes. 0 = only at the moment. */
    val leadTimeMin: Int = 0,
) {
    companion object {
        const val DEFAULT_OVERLAP_THRESHOLD = 2
    }
}
