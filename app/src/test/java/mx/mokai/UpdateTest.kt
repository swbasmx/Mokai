package mx.mokai

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun upgradesOldAccountsWithoutRewritingTheirTitles() {
        val legacy = """{"accounts":[{"kind":"PROJECT","name":"Cerdos","id":"1","date":"2026-01-01","note":"","photo":"","icon":1,"color":1,"owedToMe":false,"goal":0,"sections":["Alimento"],"entries":[{"amount":85000,"title":"Aporte","date":"2026-02-10","section":"Alimento","id":"2"}],"pinned":true,"archived":false}],"grid":true,"summary":true,"photoColors":true,"hidden":true,"theme":2}"""
        val book = decodeBook(legacy)
        val project = book.accounts.single()
        assertTrue(book.hidden && book.grid && project.pinned)
        assertEquals(85000L, project.balance)
        assertEquals("Aporte", project.entries.single().title)
        assertEquals("Alimento", movementTitle(project, false, "Alimento"))
        assertEquals("Gasto", movementTitle(project, false, ""))
        assertEquals(book, decodeBook(encodeBook(book)))
    }

    private fun archive(book: Book) = ByteArrayOutputStream().also { exportArchive(book, it) }.toByteArray()

    @Test fun portableBackupRemapsLocalPhotos() {
        val original = tmp.newFile().apply { writeText("foto") }
        val goal = Account(Kind.SAVING, "Moto", photo = original.path, goal = 50000,
            entries = listOf(Entry(3200, "Depósito")), target = LocalDate.of(2030,1,1))
        val book = Book(listOf(goal), palette = 12, customColor = -321, coverShape = 2,
            coverSize = 2, sort = 3, reverse = true, amoled = true, compactMoney = true, haptics = false)
        val dir = tmp.newFolder()
        val restored = readArchive(archive(book).inputStream(), dir) { assertEquals("foto", String(it)) }
        val photo = dir.listFiles()!!.single()
        assertEquals("foto", photo.readText())
        assertEquals(book.copy(accounts = listOf(goal.copy(photo = photo.absolutePath))), restored)
    }

    @Test fun brokenArchiveLeavesNoImportedPhotos() {
        val photo = tmp.newFile().apply { writeText("datos") }
        val data = archive(Book(listOf(Account(Kind.DEBT, "Uno", photo=photo.path), Account(Kind.SAVING,"Dos", photo=photo.path))))
        val dir = tmp.newFolder()
        val damaged = data.copyOf().apply { this[lastIndex] = 0 }
        for (bytes in listOf(data.copyOf(6), data.copyOf(data.size-1), damaged, data + 5.toByte())) {
            assertThrows(Exception::class.java) { readArchive(bytes.inputStream(), dir) {} }
            assertEquals(0, dir.listFiles()!!.size)
            assertEquals("datos", photo.readText())
        }
    }

    @Test fun rejectsDuplicateAccountsAndOverdrawnBalances() {
        val a = Account(Kind.SAVING,"Moto")
        for (bad in listOf(listOf(a,a), listOf(a.copy(entries=listOf(Entry(-1,"Retiro")))))) {
            assertThrows(IllegalArgumentException::class.java) { readArchive(archive(Book(bad)).inputStream(),tmp.root) {} }
        }
    }
}
