package pl.syzygy.backup

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import pl.syzygy.data.db.CalendarDatabase
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * SPEC.md: Auto Backup covers the database and the settings but leaves out CalendarEntry (calendar.db).
 * Unit tests run with the module directory as the working directory.
 */
class AutoBackupRulesTest {

    private val calendarFiles = listOf("", "-wal", "-shm", "-journal").map { CalendarDatabase.FILE_NAME + it }.toSet()

    private fun excludes(file: String, section: String? = null): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/$file"))
        val root = section?.let { doc.getElementsByTagName(it).item(0) as Element } ?: doc.documentElement
        val nodes = root.getElementsByTagName("exclude")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .map { "${it.getAttribute("domain")}:${it.getAttribute("path")}" }
            .toSet()
    }

    private val expected = calendarFiles.map { "database:$it" }.toSet()

    @Test
    fun `old Android rules exclude only the calendar database`() {
        assertEquals(expected, excludes("backup_rules.xml"))
    }

    @Test
    fun `Android 12 rules exclude only the calendar database in cloud backup and device transfer`() {
        assertEquals(expected, excludes("data_extraction_rules.xml", "cloud-backup"))
        assertEquals(expected, excludes("data_extraction_rules.xml", "device-transfer"))
    }
}
