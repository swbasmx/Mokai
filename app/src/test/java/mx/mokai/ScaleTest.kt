package mx.mokai

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ScaleTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun largeBookRoundTripAndArchiveOffline() {
        val accountCount = 500
        val totalMoves = 10_000
        val movesPerAccount = totalMoves / accountCount
        val currencyCycle = listOf("MXN", "USD", "EUR", "JPY", "KWD")
        val baseDate = LocalDate.of(2020, 1, 1)

        val expectedBalances = LinkedHashMap<String, Long>()
        val expectedCurrencies = LinkedHashMap<String, String>()

        val tBuild0 = System.nanoTime()
        val accounts = (0 until accountCount).map { a ->
            val currency = currencyCycle[a % currencyCycle.size]
            val entries = (0 until movesPerAccount).map { m ->
                val global = a * movesPerAccount + m
                val sign = if (Kind.entries[a % Kind.entries.size] != Kind.PROJECT && m > 0 && (a + m) % 4 == 0) -1L else 1L
                // Monto en unidades menores de la moneda de la cuenta (sin mezclar monedas).
                val magnitude = (global % 5000 + 1).toLong()
                val amount = sign * magnitude
                Entry(
                    amount = amount,
                    title = "m$a-$m",
                    date = baseDate.plusDays((global % 3650).toLong()),
                    section = "s${m % 3}",
                    id = "e-$a-$m",
                    createdAt = 1_700_000_000_000L + global
                )
            }
            val account = Account(
                kind = Kind.entries[a % Kind.entries.size],
                name = "Cuenta $a",
                id = "a-$a",
                date = baseDate.plusDays((a % 1000).toLong()),
                note = "nota $a",
                photo = "",
                icon = a % 3,
                color = a % 3,
                owedToMe = a % 2 == 0,
                goal = (a * 1000L),
                sections = listOf("s0", "s1", "s2"),
                entries = entries,
                pinned = a % 10 == 0,
                archived = a % 7 == 0,
                target = if (a % 5 == 0) baseDate.plusDays(a.toLong()) else null,
                currency = currency,
                customCover = if (a % 11 == 0) 0xFF112233.toInt() else null,
                historyOrder = a % 4
            )
            expectedBalances[account.id] = entries.sumOf { it.amount }
            expectedCurrencies[account.id] = currency
            account
        }
        val book = Book(
            accounts = accounts,
            grid = true,
            summary = true,
            photoColors = false,
            hidden = false,
            theme = 2,
            palette = 4,
            customColor = 0xFF445566.toInt(),
            amoled = true,
            coverSize = 2,
            coverShape = 1,
            sort = 3,
            reverse = true,
            haptics = false,
            compactMoney = true,
            language = "es",
            defaultCurrency = "MXN",
            intensity = 2,
            density = 1,
            trash = emptyList()
        )
        val buildNanos = System.nanoTime() - tBuild0

        assertEquals(accountCount, book.accounts.size)
        assertEquals(totalMoves, book.accounts.sumOf { it.entries.size })

        // Saldos por cuenta y preservación de decimales por moneda (sin mezclar monedas).
        book.accounts.forEach { account ->
            val expected = expectedBalances.getValue(account.id)
            assertEquals("Saldo incorrecto en ${account.id}", expected, account.balance)
            assertEquals(expectedCurrencies.getValue(account.id), account.currency)
            val rendered = plainMoney(account.balance, account.currency)
            val reparsed = parseMoney(rendered, account.currency)
            assertEquals("Decimal no preservado para ${account.currency}", account.balance, reparsed)
        }

        val tEncode0 = System.nanoTime()
        val encoded = encodeBook(book)
        val encodeNanos = System.nanoTime() - tEncode0

        val tDecode0 = System.nanoTime()
        val decoded = decodeBook(encoded)
        val decodeNanos = System.nanoTime() - tDecode0

        assertEquals(book.accounts.size, decoded.accounts.size)
        assertEquals(book, decoded)
        // Orden exacto de cuentas y movimientos.
        book.accounts.forEachIndexed { ai, account ->
            val da = decoded.accounts[ai]
            assertEquals(account.id, da.id)
            assertEquals(account.currency, da.currency)
            assertEquals(account.historyOrder, da.historyOrder)
            assertEquals(account.entries.size, da.entries.size)
            account.entries.forEachIndexed { ei, entry ->
                val de = da.entries[ei]
                assertEquals(entry.id, de.id)
                assertEquals(entry.amount, de.amount)
                assertEquals(entry.date, de.date)
                assertEquals(entry.section, de.section)
                assertEquals(entry.title, de.title)
                assertEquals(entry.createdAt, de.createdAt)
            }
        }

        // Archivo offline sin fotos.
        val tExport0 = System.nanoTime()
        val out = ByteArrayOutputStream()
        exportArchive(decoded, out)
        val bytes = out.toByteArray()
        val exportNanos = System.nanoTime() - tExport0

        val tRead0 = System.nanoTime()
        val archived = readArchive(ByteArrayInputStream(bytes), tmp.newFolder("archive-offline")) { _ ->
            error("No debe validar fotos cuando no hay fotos")
        }
        val readNanos = System.nanoTime() - tRead0

        assertEquals(decoded, archived)
        assertEquals(totalMoves, archived.accounts.sumOf { it.entries.size })
        archived.accounts.forEach { account ->
            assertTrue(account.photo.isEmpty())
            assertEquals(expectedBalances.getValue(account.id), account.balance)
        }

        println(
            "ScaleTest 500 cuentas / $totalMoves movimientos: " +
                "build=${ms(buildNanos)}ms, " +
                "encode=${ms(encodeNanos)}ms, " +
                "decode=${ms(decodeNanos)}ms, " +
                "exportArchive=${ms(exportNanos)}ms, " +
                "readArchive=${ms(readNanos)}ms, " +
                "archiveBytes=${bytes.size}"
        )
    }

    @Test
    fun singleAccountTenThousandMovementsOrderingModes() {
        val total = 10_000
        val baseDate = LocalDate.of(1990, 1, 1)
        val entries = (0 until total).map { i ->
            val absAmount = (i + 1).toLong() // abs único: evita ambigüedad en modos 2/3
            val signed = if (i % 3 == 0) -absAmount else absAmount
            Entry(
                amount = signed,
                title = "mov-$i",
                date = baseDate.plusDays(i.toLong()), // 10k fechas distintas
                section = "sec-${i % 20}",
                id = "id-$i",
                createdAt = 1_700_000_000_000L + (i * 1_000L)
            )
        }

        val account = Account(
            kind = Kind.SAVING,
            name = "Única",
            id = "single",
            date = baseDate,
            note = "",
            photo = "",
            goal = 0,
            sections = (0 until 20).map { "sec-$it" },
            entries = entries,
            currency = "USD",
            historyOrder = 0
        )

        // Saldo en una sola moneda (sin mezcla).
        val expectedBalance = entries.sumOf { it.amount }
        assertEquals(expectedBalance, account.balance)
        assertEquals("USD", account.currency)
        assertEquals(expectedBalance, parseMoney(plainMoney(account.balance, "USD"), "USD"))

        val originalIds = entries.map { it.id }

        val orderedByMode = (0..3).associateWith { mode ->
            val t0 = System.nanoTime()
            val ordered = account.entries.orderedHistory(mode)
            val nanos = System.nanoTime() - t0
            println("ScaleTest 10k 1 cuenta orden=$mode: ${ms(nanos)}ms")
            ordered
        }

        // No mutación de la lista original.
        assertEquals(originalIds, account.entries.map { it.id })
        orderedByMode.values.forEach { ordered ->
            assertEquals(total, ordered.size)
            assertEquals(entries.map { it.id }.toSet(), ordered.map { it.id }.toSet())
        }

        val recent = orderedByMode.getValue(0)
        val oldest = orderedByMode.getValue(1)
        val maxAbs = orderedByMode.getValue(2)
        val minAbs = orderedByMode.getValue(3)

        // 0 recientes: fecha más nueva primero.
        assertSortedBy(recent, "recientes") { a, b -> b.date.compareTo(a.date) }
        assertEquals(entries.last().id, recent.first().id)
        assertEquals(entries.first().id, recent.last().id)

        // 1 antiguos: fecha más vieja primero.
        assertSortedBy(oldest, "antiguos") { a, b -> a.date.compareTo(b.date) }
        assertEquals(entries.first().id, oldest.first().id)
        assertEquals(entries.last().id, oldest.last().id)

        // 2 mayor abs: valor absoluto mayor primero.
        assertSortedBy(maxAbs, "mayor abs") { a, b -> abs(b.amount).compareTo(abs(a.amount)) }
        assertEquals(total.toLong(), abs(maxAbs.first().amount))
        assertEquals(1L, abs(maxAbs.last().amount))

        // 3 menor abs: valor absoluto menor primero.
        assertSortedBy(minAbs, "menor abs") { a, b -> abs(a.amount).compareTo(abs(b.amount)) }
        assertEquals(1L, abs(minAbs.first().amount))
        assertEquals(total.toLong(), abs(minAbs.last().amount))

        // Campo solicitado por el modelo.
        val withOrder = account.copy(historyOrder = 2)
        assertEquals(2, withOrder.historyOrder)
    }

    private fun assertSortedBy(items: List<Entry>, label: String, cmp: (Entry, Entry) -> Int) {
        for (i in 0 until items.lastIndex) {
            val left = items[i]
            val right = items[i + 1]
            assertTrue(
                "Orden incorrecto ($label) en índice $i: ${left.id}(${left.date},${left.amount},${left.createdAt}) vs " +
                    "${right.id}(${right.date},${right.amount},${right.createdAt})",
                cmp(left, right) <= 0
            )
        }
    }

    private fun ms(nanos: Long): String = String.format(Locale.US, "%.2f", nanos / 1_000_000.0)
}
