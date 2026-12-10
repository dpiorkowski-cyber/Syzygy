package pl.syzygy.backup

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.syzygy.data.repository.BackupRepository
import pl.syzygy.domain.time.localNow
import pl.syzygy.notify.RescheduleWorker
import java.io.IOException
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A file read and checked, waiting for the user to pick the import mode. */
data class PendingImport(val content: BackupContent, val conflicts: List<NameConflict>)

data class ImportResult(val phases: Int, val cycles: Int, val skippedCycles: Int, val combinations: Int = 0)

/**
 * JSON export and import through files picked in the system file picker (no storage permission needed).
 * After an import the alarms and the calendar are planned again.
 */
@Singleton
class BackupService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: BackupRepository,
    private val clock: Clock,
) {
    private val resolver get() = context.contentResolver

    /** "syzygy-2026-12-10.json" with today's date. */
    fun fileName(): String = "syzygy-${clock.localNow().toLocalDate()}.json"

    /** "syzygy-sen-2026-12-10.json" for a single cycle. */
    fun cycleFileName(cycleName: String): String {
        val safe = cycleName.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').take(MAX_NAME).ifEmpty { "cykl" }
        return "syzygy-$safe-${clock.localNow().toLocalDate()}.json"
    }

    suspend fun exportAll(uri: Uri) = write(uri, BackupCodec.encode(repository.exportAll()))

    /** @return false when the cycle no longer exists. */
    suspend fun exportCycle(cycleId: String, uri: Uri): Boolean {
        val content = repository.exportCycle(cycleId) ?: return false
        write(uri, BackupCodec.encode(content))
        return true
    }

    /** @throws BackupException when the file is not a Syzygy backup or cannot be read. */
    suspend fun read(uri: Uri): PendingImport {
        val text = withContext(Dispatchers.IO) {
            try {
                resolver.openInputStream(uri)?.use { input ->
                    // A real backup is small: refuse anything huge instead of running out of memory.
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(BUFFER)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        if (out.size() > MAX_BYTES) throw BackupException(BackupException.Reason.INVALID)
                    }
                    out.toByteArray().decodeToString()
                } ?: throw BackupException(BackupException.Reason.INVALID)
            } catch (e: IOException) {
                throw BackupException(BackupException.Reason.INVALID, e)
            }
        }
        val content = BackupCodec.decode(text)
        val existing = repository.exportAll()
        return PendingImport(content, ImportPlanner.conflicts(existing.phases, content.phases))
    }

    suspend fun apply(pending: PendingImport, mode: ImportMode, choices: Map<String, ConflictChoice>): ImportResult {
        val result = when (mode) {
            ImportMode.REPLACE -> {
                repository.replaceAll(pending.content)
                ImportResult(pending.content.phases.size, pending.content.cycles.size, 0, pending.content.combinations.size)
            }
            ImportMode.APPEND -> {
                val existing = repository.exportAll()
                val plan = ImportPlanner.planAppend(
                    existingPhases = existing.phases,
                    existingCycles = existing.cycles,
                    imported = pending.content,
                    choices = choices,
                    newId = { UUID.randomUUID().toString() },
                    existingCombinationIds = existing.combinations.mapTo(hashSetOf()) { it.id },
                )
                repository.append(plan)
                ImportResult(plan.phases.size, plan.cycles.size, plan.skippedCycles, plan.combinations.size)
            }
        }
        RescheduleWorker.runNow(context)
        return result
    }

    private suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        // "wt" truncates a file that is being overwritten.
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open $uri")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    private companion object {
        const val MAX_BYTES = 10 * 1024 * 1024
        const val BUFFER = 8 * 1024
        const val MAX_NAME = 40
    }
}
