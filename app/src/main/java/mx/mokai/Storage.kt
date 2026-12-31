package mx.mokai

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val BOOK_FILE = "book.json"
private val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

@Synchronized fun loadBook(context: Context): Book {
    val file = AtomicFile(File(context.filesDir, BOOK_FILE))
    if (!file.baseFile.exists() && !File(context.filesDir, "$BOOK_FILE.bak").exists()) return Book()
    return decodeBook(String(file.readFully(), Charsets.UTF_8))
}

@Synchronized fun storeBook(context: Context, book: Book) {
    val file = AtomicFile(File(context.filesDir, BOOK_FILE))
    val out = file.startWrite()
    try {
        out.write(encodeBook(book).toByteArray(Charsets.UTF_8))
        file.finishWrite(out)
    } catch (t: Throwable) {
        file.failWrite(out)
        throw t
    }
}

internal fun encodeBook(book: Book): String {
    val accounts = JSONArray()
    for (account in book.accounts + book.trash.map { it.data }) {
        val sections = JSONArray()
        for (section in account.sections) sections.put(section)

        val entries = JSONArray()
        for (entry in account.entries) {
            entries.put(
                JSONObject()
                    .put("amount", entry.amount)
                    .put("title", entry.title)
                    .put("date", entry.date.format(ISO_DATE))
                    .put("section", entry.section)
                    .put("id", entry.id)
                    .put("createdAt", entry.createdAt)
            )
        }

        accounts.put(
            JSONObject()
                .put("kind", account.kind.name)
                .put("name", account.name)
                .put("id", account.id)
                .put("date", account.date.format(ISO_DATE))
                .put("note", account.note)
                .put("photo", account.photo)
                .put("icon", account.icon)
                .put("color", account.color)
                .put("customCover", account.customCover)
                .put("currency", account.currency)
                .put("historyOrder", account.historyOrder)
                .put("owedToMe", account.owedToMe)
                .put("goal", account.goal)
                .put("sections", sections)
                .put("entries", entries)
                .put("pinned", account.pinned)
                .put("archived", account.archived)
                .put("target", account.target?.toString() ?: "")
        )
    }

    val trash = JSONArray()
    book.trash.forEach { item ->
        trash.put(JSONObject().put("whole",item.whole).put("removed",item.removed.toString())
            .put("key",item.key).put("account", accounts.remove(book.accounts.size)))
    }
    return JSONObject()
        .put("trash",trash)
        .put("intensity",book.intensity)
        .put("density",book.density)
        .put("gestures",book.gestures)
        .put("language",book.language)
        .put("defaultCurrency",book.defaultCurrency)
        .put("accounts", accounts)
        .put("grid", book.grid)
        .put("summary", book.summary)
        .put("photoColors", book.photoColors)
        .put("hidden", book.hidden)
        .put("theme", book.theme)
        .put("palette", book.palette)
        .put("customColor", book.customColor)
        .put("amoled", book.amoled)
        .put("coverSize", book.coverSize)
        .put("coverShape", book.coverShape)
        .put("sort", book.sort)
        .put("reverse", book.reverse)
        .put("haptics", book.haptics)
        .put("compactMoney", book.compactMoney)
        .toString()
}

internal fun decodeBook(text: String): Book {
    val root = JSONObject(text)
    val arr = root.getJSONArray("accounts")
    val active = arr.length()
    val deleted = root.optJSONArray("trash") ?: JSONArray()
    for (i in 0 until deleted.length()) arr.put(deleted.getJSONObject(i).getJSONObject("account"))
    val accounts = mutableListOf<Account>()
    for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)

        val sectionsArray = o.getJSONArray("sections")
        val sections = mutableListOf<String>()
        for (j in 0 until sectionsArray.length()) sections += sectionsArray.getString(j)

        val entriesArray = o.getJSONArray("entries")
        val entries = mutableListOf<Entry>()
        for (j in 0 until entriesArray.length()) {
            val e = entriesArray.getJSONObject(j)
            entries += Entry(
                amount = e.getLong("amount"),
                title = e.getString("title"),
                date = LocalDate.parse(e.getString("date"), ISO_DATE),
                section = e.getString("section"),
                id = e.getString("id"),
                createdAt = e.optLong("createdAt", j.toLong())
            )
        }

        accounts += Account(
            kind = Kind.valueOf(o.getString("kind")),
            name = o.getString("name"),
            id = o.getString("id"),
            date = LocalDate.parse(o.getString("date"), ISO_DATE),
            note = o.getString("note"),
            photo = o.getString("photo"),
            icon = o.getInt("icon"),
            color = o.getInt("color"),
            customCover = if (o.isNull("customCover")) null else o.getInt("customCover"),
            currency = o.optString("currency", "MXN").also { require(it in currencies) },
            historyOrder = o.optInt("historyOrder",0).coerceIn(0,3),
            owedToMe = o.getBoolean("owedToMe"),
            goal = o.getLong("goal"),
            sections = sections,
            entries = entries,
            pinned = o.getBoolean("pinned"),
            archived = o.getBoolean("archived"),
            target = o.optString("target").takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
        )
    }

    val trash = (0 until deleted.length()).map { i ->
        val node = deleted.getJSONObject(i)
        Removed(accounts[active+i], node.getBoolean("whole"), LocalDate.parse(node.getString("removed")), node.getString("key"))
    }
    require(trash.map { it.key }.distinct().size == trash.size)
    return Book(
        accounts = accounts.take(active), trash = trash,
        intensity = root.optInt("intensity",1).coerceIn(0,3),
        density = root.optInt("density",1).coerceIn(0,2),
        gestures = root.optBoolean("gestures", true),
        language = root.optString("language","auto").also { require(it in listOf("auto","es","en")) },
        defaultCurrency = root.optString("defaultCurrency","MXN").also { require(it in currencies) },
        grid = root.getBoolean("grid"),
        summary = root.getBoolean("summary"),
        photoColors = root.getBoolean("photoColors"),
        hidden = root.getBoolean("hidden"),
        theme = root.getInt("theme"),
        palette = root.optInt("palette", 0).coerceIn(0, 13),
        customColor = root.optInt("customColor", Book().customColor),
        amoled = root.optBoolean("amoled", false),
        coverSize = root.optInt("coverSize", 1).coerceIn(0, 2),
        coverShape = root.optInt("coverShape", 0).coerceIn(0, 2),
        sort = root.optInt("sort", 0).coerceIn(0, 4),
        reverse = root.optBoolean("reverse", false),
        haptics = root.optBoolean("haptics", true),
        compactMoney = root.optBoolean("compactMoney", false)
    )
}
