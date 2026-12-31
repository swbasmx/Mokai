package mx.mokai

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class HistoryTest {
    private val today = LocalDate.of(2026, 3, 15)
    private val original = Entry(100000, "Compra", today.minusDays(1), createdAt = 30)
    private val first = Entry(-40000, "Abono", today, createdAt = 40)
    private val last = Entry(-30000, "Pago", today, createdAt = 50)
    private val debt = Account(Kind.DEBT, "Tienda", entries = listOf(original, first, last))

    @Test fun editsDoNotDisplaceNewerPayments() {
        val edited = first.copy(title = "Corregido")
        val entries = listOf(last, edited, original)
        assertEquals(listOf(last, edited, original), entries.orderedHistory(0))
        assertEquals(listOf(original, edited, last), entries.orderedHistory(1))
        assertEquals(listOf(original, edited, last), entries.orderedHistory(2))
        assertEquals(listOf(last, edited, original), entries.orderedHistory(3))
        val tied = last.copy(createdAt = first.createdAt)
        assertEquals(listOf(tied, first), listOf(first, tied).orderedHistory(0))
    }

    @Test fun oldBackupsUseInsertionOrderAndKeepBalances() {
        val data = JSONObject(encodeBook(Book(listOf(debt))))
        data.remove("gestures")
        val item = data.getJSONArray("accounts").getJSONObject(0)
        item.remove("historyOrder")
        val arr = item.getJSONArray("entries")
        for (i in 0 until arr.length()) arr.getJSONObject(i).remove("createdAt")
        val migrated = decodeBook(data.toString())
        assertTrue(migrated.gestures)
        val a = migrated.accounts.single()
        assertEquals(last.id, a.entries.orderedHistory(a.historyOrder).first().id)
        assertEquals(debt.balance, a.balance)
        val other = Account(Kind.SAVING, "Vacaciones", historyOrder = 3)
        val book = Book(listOf(a.copy(historyOrder = 2), other), gestures = false)
        assertEquals(book, decodeBook(encodeBook(book)))
    }

    @Test fun warningsAreSpecificToChangedData() {
        val duplicate = last.copy(id = "another")
        assertEquals(1, debt.copy(entries = debt.entries + duplicate).reviewReasons(debt,today).size)
        assertTrue(debt.copy(historyOrder = 2).reviewReasons(debt,today).isEmpty())
        val unusual = Entry(100_000_000, "Cargo", today.plusDays(1))
        assertEquals(2, debt.copy(entries = debt.entries + unusual).reviewReasons(debt,today).size)
        assertTrue(debt.copy(entries = debt.entries + last.copy(id="2", date=today.minusDays(2))).reviewReasons(debt,today).isEmpty())
    }

    @Test fun oneCentShortIsNotComplete() {
        val a = Account(Kind.SAVING, "Meta", goal = 1_000_000_000L, entries = listOf(Entry(999_999_999,"Ingreso")))
        assertEquals(99, a.progressPercent())
        assertEquals(100, a.copy(entries=a.entries + Entry(1,"Ingreso")).progressPercent())
        assertEquals(99, Account(Kind.DEBT,"Compra",entries=listOf(Entry(10000,"Inicial"), Entry(-9999,"Abono"))).progressPercent())
    }
}
