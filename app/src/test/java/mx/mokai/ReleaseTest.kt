package mx.mokai

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReleaseTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun perCurrencyPrecision() {
        assertEquals(12L, parseMoney("12", "JPY"))
        assertNull(parseMoney("12.10", "JPY"))
        assertEquals(1200L, parseMoney("12", "USD"))
        assertEquals(12001L, parseMoney("12.001", "KWD"))
        assertEquals("12.001", plainMoney(12001, "KWD"))
        assertEquals("JPY 12", money(12, false, "JPY"))
        assertEquals("USD 12.00", money(1200, false, "USD"))
    }

    @Test fun restoringSectionKeepsSubsequentMovements() {
        val a = Account(Kind.PROJECT,"Cerdos", sections=listOf("Alimento"), entries=listOf(Entry(200,"Maíz",section="Alimento")))
        val empty = a.copy(entries = emptyList(), sections = emptyList())
        val book = Book(listOf(a)).withAccount(empty).withAccount(empty.copy(entries=listOf(Entry(100,"Agua"))))
        val restored = book.restore(book.trash.single())!!
        assertEquals(300L,restored.accounts.single().balance)
        assertEquals(a.sections,restored.accounts.single().sections)
        assertTrue(restored.trash.isEmpty())
        assertNull(restored.restore(book.trash.single()))
    }

    @Test fun cannotRestoreWithdrawalThatWouldOverdraw() {
        val a = Account(Kind.SAVING,"Meta", entries=listOf(Entry(200,"Ingreso"),Entry(-100,"Retiro")))
        val b = Book(listOf(a)).withAccount(a.copy(entries=a.entries.take(1)))
        val next = b.withAccount(a.copy(entries=listOf(Entry(50,"Saldo"))))
        assertNull(next.restore(b.trash.single()))
        assertEquals(1,b.purge(LocalDate.now().plusDays(29)).trash.size)
        assertTrue(b.purge(LocalDate.now().plusDays(30)).trash.isEmpty())
    }

    @Test fun trashPhotosAndPreferencesRoundTrip() {
        val photo = tmp.newFile().apply { writeText("jpeg") }
        val a = Account(Kind.DEBT,"Test", currency="USD", customCover=-1,photo=photo.path)
        val book = Book(language="en",intensity=3,defaultCurrency="JPY",trash=listOf(Removed(a,true)))
        val bytes = ByteArrayOutputStream().also { exportArchive(book,it) }.toByteArray()
        val result = readArchive(bytes.inputStream(),tmp.newFolder()) {}
        assertEquals(book.language,result.language)
        assertEquals(book.defaultCurrency,result.defaultCurrency)
        val recovered = result.restore(result.trash.single())!!.accounts.single()
        assertEquals(a,recovered.copy(photo=photo.path))
        assertNotEquals(a.photo,recovered.photo)
        assertEquals("jpeg",java.io.File(recovered.photo).readText())
    }
}
