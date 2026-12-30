package mx.mokai

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

private fun day(y: Int, m: Int, d: Int): LocalDate = LocalDate.of(y, m, d)

class ModelTest {

    @Test
    fun parseMoneyMxn() {
        assertEquals(0L, parseMoney("0"))
        assertEquals(5000L, parseMoney("50.00"))
        assertEquals(123456L, parseMoney("1234.56"))
        assertEquals(123456L, parseMoney("1234,56"))
        assertEquals(999999999999L, parseMoney("9999999999.99"))
        assertNull(parseMoney("abc"))
        assertNull(parseMoney("12.345"))
        assertNull(parseMoney("-12.34"))
    }

    @Test
    fun moneyMxnIncludingNegatives() {
        assertEquals("$1,234.56", money(123456L))
        assertEquals("$-1,234.56", money(-123456L))
        assertEquals("$0.00", money(0L))
        assertEquals("$••••", money(-123456L, hidden = true))
    }

    @Test
    fun debtBalanceWithInterestAndPayments() {
        val debt = Account(
            kind = Kind.DEBT,
            name = "Tarjeta",
            entries = listOf(
                Entry(100000L, "Compra", day(2026, 1, 5), "Consumo", "e1"),
                Entry(2500L, "Interés", day(2026, 1, 31), "Cargos", "e2"),
                Entry(-40000L, "Abono", day(2026, 2, 10), "", "e3")
            )
        )
        assertEquals(62500L, debt.balance)
        assertEquals(102500L, debt.total)
        assertEquals("Debo", debt.label)
        assertEquals("Me deben", debt.copy(owedToMe = true).label)
    }

    @Test
    fun projectSections() {
        val project = Account(
            kind = Kind.PROJECT,
            name = "Casa",
            sections = listOf("Cimientos", "Techo"),
            entries = listOf(
                Entry(50000L, "Cemento", day(2026, 3, 1), "Cimientos", "e1"),
                Entry(30000L, "Lámina", day(2026, 3, 2), "Techo", "e2")
            )
        )
        assertEquals(listOf("Cimientos", "Techo"), project.sections)
        assertEquals("Cimientos", project.entries[0].section)
        assertEquals(80000L, project.balance)
        assertEquals(80000L, project.total)
        assertEquals("Inversión", project.label)
    }

    @Test
    fun savingGoalWithWithdrawal() {
        val goal = 100000L
        val saving = Account(
            kind = Kind.SAVING,
            name = "Viaje",
            goal = goal,
            entries = listOf(
                Entry(60000L, "Depósito", day(2026, 4, 1), "", "e1"),
                Entry(30000L, "Bono", day(2026, 4, 2), "", "e2"),
                Entry(-25000L, "Retiro", day(2026, 4, 10), "", "e3")
            )
        )
        assertEquals(65000L, saving.balance)
        assertEquals(90000L, saving.total)
        assertEquals(35000L, goal - saving.balance)
        assertEquals("Ahorro", saving.label)
    }

    @Test
    fun jsonRoundtripPreservesEveryField() {
        val book = Book(
            accounts = listOf(
                Account(
                    kind = Kind.PROJECT,
                    name = "Casa",
                    id = "a-1",
                    date = day(2024, 1, 2),
                    note = "nota con acentos ñ",
                    photo = "content://foto/1",
                    icon = 7,
                    color = -12345,
                    owedToMe = true,
                    goal = 900000L,
                    sections = listOf("Materiales", "Mano de obra"),
                    entries = listOf(
                        Entry(250000L, "Abono", day(2024, 1, 2), "Materiales", "e-1"),
                        Entry(-1250L, "Retiro", day(2025, 11, 30), "", "e-2")
                    ),
                    pinned = true,
                    archived = false
                ),
                Account(
                    kind = Kind.SAVING,
                    name = "Fondo",
                    id = "a-2",
                    date = day(2025, 11, 30),
                    note = "",
                    photo = "",
                    icon = 2,
                    color = 3,
                    owedToMe = false,
                    goal = 500000L,
                    sections = emptyList(),
                    entries = emptyList(),
                    pinned = false,
                    archived = true
                )
            ),
            grid = true,
            summary = false,
            photoColors = false,
            hidden = true,
            theme = 2
        )

        val text = encodeBook(book)
        val root = JSONObject(text)
        assertEquals(2, root.getJSONArray("accounts").length())
        assertEquals(true, root.getBoolean("grid"))
        assertEquals(false, root.getBoolean("summary"))
        assertEquals(false, root.getBoolean("photoColors"))
        assertEquals(true, root.getBoolean("hidden"))
        assertEquals(2, root.getInt("theme"))

        val a0 = root.getJSONArray("accounts").getJSONObject(0)
        assertEquals("PROJECT", a0.getString("kind"))
        assertEquals("2024-01-02", a0.getString("date"))
        assertEquals(900000L, a0.getLong("goal"))
        assertEquals(7, a0.getInt("icon"))
        assertEquals(-12345, a0.getInt("color"))
        assertEquals(true, a0.getBoolean("owedToMe"))
        assertEquals(true, a0.getBoolean("pinned"))
        assertEquals(false, a0.getBoolean("archived"))
        assertEquals("Materiales", a0.getJSONArray("sections").getString(0))
        assertEquals("Mano de obra", a0.getJSONArray("sections").getString(1))
        assertEquals(2, a0.getJSONArray("entries").length())
        val e0 = a0.getJSONArray("entries").getJSONObject(0)
        assertEquals(250000L, e0.getLong("amount"))
        assertEquals("2024-01-02", e0.getString("date"))
        assertEquals("e-1", e0.getString("id"))

        assertEquals(book, decodeBook(text))
        assertEquals(Book(), decodeBook(encodeBook(Book())))
    }

    @Test(expected = JSONException::class)
    fun decodeBookPropagatesCorruption() {
        decodeBook("{no es json")
    }

    @Test(expected = JSONException::class)
    fun decodeBookRejectsMissingFields() {
        decodeBook("{}")
    }
}
