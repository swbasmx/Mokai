package mx.mokai

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EncryptionTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun encrypted(book: Book, pass: String = "clave-segura"): ByteArray =
        ByteArrayOutputStream().also { exportEncryptedArchive(book, it, pass.toCharArray()) }.toByteArray()

    @Test fun encryptedArchiveRoundTripStreamsLargePhoto() {
        val photo = tmp.newFile().apply { writeBytes(ByteArray(200_000) { (it * 31 % 251).toByte() }) }
        val account = Account(Kind.SAVING, "Moto", photo = photo.path, goal = 50000,
            entries = listOf(Entry(3200, "Depósito")))
        val book = Book(listOf(account), palette = 12, customColor = -321, coverShape = 2,
            coverSize = 2, sort = 3, reverse = true, amoled = true, compactMoney = true, haptics = false)
        val data = encrypted(book)
        assertTrue(isEncryptedBackup(ByteArrayInputStream(data)))
        assertFalse(String(data, Charsets.ISO_8859_1).contains("Moto"))
        val dir = tmp.newFolder()
        val restored = openEncryptedArchive(ByteArrayInputStream(data), "clave-segura".toCharArray()).use { stream ->
            readArchive(stream, dir) { bytes -> assertArrayEquals(photo.readBytes(), bytes) }
        }
        val saved = dir.listFiles()!!.single()
        assertArrayEquals(photo.readBytes(), saved.readBytes())
        assertEquals(book.copy(accounts = listOf(account.copy(photo = saved.absolutePath))), restored)
    }

    @Test fun plainArchiveIsNotDetectedAsEncrypted() {
        val plain = ByteArrayOutputStream().also { exportArchive(Book(listOf(Account(Kind.SAVING, "Moto"))), it) }.toByteArray()
        assertFalse(isEncryptedBackup(ByteArrayInputStream(plain)))
    }

    @Test fun wrongPasswordIsRejectedWithoutImportedPhotos() {
        val photo = tmp.newFile().apply { writeText("datos") }
        val data = encrypted(Book(listOf(Account(Kind.SAVING, "Moto", photo = photo.path))))
        val dir = tmp.newFolder()
        val failure = assertThrows(BackupPasswordException::class.java) {
            openEncryptedArchive(ByteArrayInputStream(data), "incorrecta".toCharArray()).use { stream ->
                readArchive(stream, dir) {}
            }
        }
        assertTrue(failure.message!!.isNotEmpty())
        assertEquals(0, dir.listFiles()!!.size)
        assertEquals("datos", photo.readText())
    }

    @Test fun truncatedArchiveIsRejected() {
        val data = encrypted(Book(listOf(Account(Kind.SAVING, "Moto"))))
        val dir = tmp.newFolder()
        for (cut in listOf(5, 20, data.size / 2, data.size - 1, data.size - 20)) {
            assertThrows(Exception::class.java) {
                openEncryptedArchive(ByteArrayInputStream(data.copyOf(cut)), "clave-segura".toCharArray()).use { stream ->
                    readArchive(stream, dir) {}
                }
            }
            assertEquals(0, dir.listFiles()!!.size)
        }
    }

    @Test fun tamperedAndTrailingArchiveIsRejected() {
        val data = encrypted(Book(listOf(Account(Kind.SAVING, "Moto"))))
        val dir = tmp.newFolder()
        for (pos in listOf(8, 12, 13, 20, 30, 41, 42, data.size / 2, data.size - 1)) {
            val bad = data.copyOf().apply { this[pos] = (this[pos].toInt() xor 0x55).toByte() }
            assertThrows(Exception::class.java) {
                openEncryptedArchive(ByteArrayInputStream(bad), "clave-segura".toCharArray()).use { stream ->
                    readArchive(stream, dir) {}
                }
            }
            assertEquals(0, dir.listFiles()!!.size)
        }
        assertThrows(IOException::class.java) {
            openEncryptedArchive(ByteArrayInputStream(data + 7.toByte()), "clave-segura".toCharArray()).use { stream ->
                readArchive(stream, dir) {}
            }
        }
        assertEquals(0, dir.listFiles()!!.size)
    }
}
