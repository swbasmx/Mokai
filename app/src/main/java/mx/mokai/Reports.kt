@file:OptIn(ExperimentalMaterial3Api::class)

package mx.mokai

import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExtraActions(account: Account, close: () -> Unit) {
    val extra = LocalExtra.current
    fun fire(action: String) {
        extra(action)
        close()
    }

    if (account.kind == Kind.PROJECT) {
        DropdownMenuItem(
            text = { Text(t("Estadísticas", "Statistics")) },
            onClick = { fire("stats") },
            leadingIcon = { Icon(Icons.Rounded.BarChart, contentDescription = null) }
        )
    }
    DropdownMenuItem(
        text = { Text(t("Exportar PDF", "Export PDF")) },
        onClick = { fire("pdf") },
        leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) }
    )
    DropdownMenuItem(
        text = { Text(t("Exportar CSV", "Export CSV")) },
        onClick = { fire("csv") },
        leadingIcon = { Icon(Icons.Rounded.TableChart, contentDescription = null) }
    )
    if (account.kind == Kind.PROJECT) {
        DropdownMenuItem(
            text = { Text(t("Duplicar", "Duplicate")) },
            onClick = { fire("copy") },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) }
        )
    }
}

@Composable
fun ExtraDialog(
    action: String,
    account: Account,
    duplicate: (Account) -> Unit,
    close: () -> Unit
) {
    when (action) {
        "stats" -> StatsDialog(account, close)
        "copy" -> DuplicateDialog(account, duplicate, close)
        "pdf", "csv" -> ExportDialog(action, account, close)
    }
}

private enum class StatFilter { WEEK, MONTH, YEAR, ALL, RANGE }

private data class SectionStat(val section: String, val total: Long, val count: Int)

@Composable
private fun StatsDialog(account: Account, close: () -> Unit) {
    val context = LocalContext.current
    val hidden = LocalBook.current.hidden
    val today = remember { LocalDate.now() }
    var filter by remember(account.id) { mutableStateOf(StatFilter.ALL) }
    var from by remember(account.id) { mutableStateOf(account.date) }
    var to by remember(account.id) { mutableStateOf(today) }
    val invalidRange = filter == StatFilter.RANGE && from.isAfter(to)

    val entries = remember(account.entries, filter, from, to, today) {
        when (filter) {
            StatFilter.WEEK -> {
                val start = today.minusDays((today.dayOfWeek.value - 1).toLong())
                val end = start.plusDays(6)
                account.entries.filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
            }
            StatFilter.MONTH -> {
                val start = today.withDayOfMonth(1)
                val end = today.withDayOfMonth(today.lengthOfMonth())
                account.entries.filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
            }
            StatFilter.YEAR -> account.entries.filter { it.date.year == today.year }
            StatFilter.ALL -> account.entries
            StatFilter.RANGE -> if (from.isAfter(to)) {
                emptyList()
            } else {
                account.entries.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
            }
        }
    }

    val stats = remember(entries, account.sections) {
        if (entries.isEmpty()) {
            emptyList<SectionStat>()
        } else {
            val totals = LinkedHashMap<String, Long>()
            val counts = LinkedHashMap<String, Int>()
            account.sections.forEach { raw ->
                val key = raw.trim()
                if (key.isNotEmpty()) {
                    totals[key] = 0L
                    counts[key] = 0
                }
            }
            entries.forEach { entry ->
                val key = entry.section.trim()
                totals[key] = (totals[key] ?: 0L) + abs(entry.amount)
                counts[key] = (counts[key] ?: 0) + 1
            }
            totals.map { (key, total) -> SectionStat(key, total, counts[key] ?: 0) }
                .sortedWith(compareByDescending<SectionStat> { it.total })
        }
    }
    val grandTotal = remember(entries) { entries.sumOf { abs(it.amount) } }
    val maxTotal = stats.maxOfOrNull { it.total } ?: 0L

    val options = listOf(
        StatFilter.WEEK to t("Semana", "Week"),
        StatFilter.MONTH to t("Mes", "Month"),
        StatFilter.YEAR to t("Año", "Year"),
        StatFilter.ALL to t("Todo", "All"),
        StatFilter.RANGE to t("Rango", "Range")
    )

    AlertDialog(
        onDismissRequest = close,
        title = { Text(t("Estadísticas", "Statistics")) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.forEach { (value, label) ->
                        FilterChip(
                            selected = filter == value,
                            onClick = { filter = value },
                            label = { Text(label) }
                        )
                    }
                }
                if (filter == StatFilter.RANGE) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RangeDate(t("Desde", "From"), from, Modifier.weight(1f)) {
                            pickDate(context, from) { from = it }
                        }
                        RangeDate(t("Hasta", "To"), to, Modifier.weight(1f)) {
                            pickDate(context, to) { to = it }
                        }
                    }
                    if (invalidRange) {
                        Text(
                            text = t(
                                "La fecha inicial debe ser anterior o igual a la final.",
                                "The start date must be on or before the end date."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (!invalidRange) {
                    Text(
                        text = "${entries.size} ${if (entries.size == 1) t("movimiento", "movement") else t("movimientos", "movements")} · ${money(grandTotal, hidden, account.currency)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    if (stats.isEmpty()) {
                        Text(
                            text = t("Sin movimientos en este periodo.", "No movements in this period."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        stats.forEach { item ->
                            val label = item.section.ifEmpty { t("Sin sección", "No section") }
                            val fraction = if (maxTotal > 0L) {
                                (item.total.toDouble() / maxTotal).coerceIn(0.0, 1.0).toFloat()
                            } else {
                                0f
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = money(item.total, hidden, account.currency),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Text(
                                    text = "${item.count} ${if (item.count == 1) t("movimiento", "movement") else t("movimientos", "movements")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = close) { Text(t("Cerrar", "Close")) }
        }
    )
}

@Composable
private fun RangeDate(label: String, value: LocalDate, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(value.display(), maxLines = 1)
        }
    }
}

private fun pickDate(context: Context, initial: LocalDate, onPick: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, year, month, day -> onPick(LocalDate.of(year, month + 1, day)) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth
    ).show()
}

@Composable
private fun DuplicateDialog(account: Account, duplicate: (Account) -> Unit, close: () -> Unit) {
    var name by remember(account.id) { mutableStateOf("${account.name} (${t("copia", "copy")})") }
    var withPhoto by remember(account.id) { mutableStateOf(account.photo.isNotBlank()) }
    var withNote by remember(account.id) { mutableStateOf(account.note.isNotBlank()) }
    var withEntries by remember(account.id) { mutableStateOf(false) }
    val cleanName = name.trim()
    val valid = cleanName.isNotEmpty()

    AlertDialog(
        onDismissRequest = close,
        title = { Text(t("Duplicar proyecto", "Duplicate project")) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(t("Nombre de la copia", "Copy name")) },
                    isError = !valid,
                    supportingText = if (!valid) {
                        { Text(t("Escribe un nombre para la copia.", "Enter a name for the copy.")) }
                    } else {
                        null
                    }
                )
                CheckRow(
                    label = t("Portada", "Cover"),
                    checked = withPhoto,
                    enabled = account.photo.isNotBlank()
                ) { withPhoto = it }
                CheckRow(
                    label = t("Nota", "Note"),
                    checked = withNote,
                    enabled = account.note.isNotBlank()
                ) { withNote = it }
                CheckRow(
                    label = "${t("Movimientos", "Movements")} (${account.entries.size})",
                    checked = withEntries,
                    enabled = account.entries.isNotEmpty()
                ) { withEntries = it }
                Text(
                    text = t("Se conservarán las secciones del proyecto.", "Project sections will be kept."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val entries = if (withEntries) {
                        account.entries.map { it.copy(id = UUID.randomUUID().toString()) }
                    } else {
                        emptyList()
                    }
                    val copy = account.copy(
                        name = cleanName,
                        id = UUID.randomUUID().toString(),
                        date = if (withEntries) account.date else LocalDate.now(),
                        note = if (withNote) account.note else "",
                        photo = if (withPhoto) account.photo else "",
                        entries = entries,
                        sections = account.sections.distinct(),
                        pinned = false,
                        archived = false
                    )
                    duplicate(copy)
                    close()
                }
            ) { Text(t("Duplicar", "Duplicate")) }
        },
        dismissButton = {
            TextButton(onClick = close) { Text(t("Cancelar", "Cancel")) }
        }
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ExportDialog(action: String, account: Account, close: () -> Unit) {
    val context = LocalContext.current
    val hidden = LocalBook.current.hidden
    val scope = rememberCoroutineScope()
    val isPdf = action == "pdf"
    var working by remember(account.id, action) { mutableStateOf(false) }
    var done by remember(account.id, action) { mutableStateOf(false) }
    var status by remember(account.id, action) { mutableStateOf<String?>(null) }
    var error by remember(account.id, action) { mutableStateOf<String?>(null) }

    fun write(uri: Uri) {
        if (working) return
        working = true
        done = false
        status = null
        error = null
        val snapshot = account
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("No output stream")
                    stream.buffered().use { output ->
                        if (isPdf) writePdf(snapshot, output) else writeCsv(snapshot, output)
                    }
                }
                done = true
                status = t("Archivo guardado correctamente.", "File saved successfully.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = t(
                    "No se pudo exportar el archivo. Revisa el espacio disponible e inténtalo de nuevo.",
                    "Could not export the file. Check available space and try again."
                )
            } finally {
                working = false
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) write(uri)
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) write(uri)
    }

    fun launchExport() {
        if (working) return
        status = null
        error = null
        val extension = if (isPdf) "pdf" else "csv"
        val fileName = "Mokai-${fileNamePart(account.name)}-${LocalDate.now()}.$extension"
        try {
            if (isPdf) pdfLauncher.launch(fileName) else csvLauncher.launch(fileName)
        } catch (e: Exception) {
            error = t("No se pudo abrir el selector de archivos.", "Could not open the file chooser.")
        }
    }

    AlertDialog(
        onDismissRequest = { if (!working) close() },
        title = { Text(if (isPdf) t("Exportar PDF", "Export PDF") else t("Exportar CSV", "Export CSV")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${account.entries.size} ${if (account.entries.size == 1) t("movimiento", "movement") else t("movimientos", "movements")} · ${money(account.balance, hidden, account.currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hidden) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = t(
                                "Ocultar importes está activo: el archivo exportado incluirá los importes reales.",
                                "Hide amounts is on: the exported file will include the actual amounts."
                            ),
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                if (working) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(t("Exportando…", "Exporting…"), style = MaterialTheme.typography.bodySmall)
                }
                status?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { launchExport() }, enabled = !working) {
                Text(if (hidden) t("Exportar de todos modos", "Export anyway") else t("Exportar", "Export"))
            }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !working) {
                Text(if (done) t("Cerrar", "Close") else t("Cancelar", "Cancel"))
            }
        }
    )
}

private fun fileNamePart(name: String): String {
    val clean = buildString {
        name.trim().take(48).forEach { ch ->
            append(if (ch.isLetterOrDigit() || ch == ' ' || ch == '-' || ch == '_' || ch == '.') ch else '_')
        }
    }.trim(' ', '.', '_')
    return clean.ifBlank { "Mokai" }
}

private const val PAGE_W = 595
private const val PAGE_H = 842
private const val MARGIN = 40f
private const val X_TITLE = 108f
private const val X_SECTION = 294f
private const val ROW_H = 17f
private val CONTENT_W = PAGE_W - 2 * MARGIN

private fun fit(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    val ellipsis = "…"
    val available = maxWidth - paint.measureText(ellipsis)
    if (available <= 0f) return ellipsis
    val count = paint.breakText(text, true, available, null)
    return if (count <= 0) ellipsis else text.substring(0, count).trimEnd() + ellipsis
}

private fun drawWrapped(
    canvas: Canvas,
    text: String,
    paint: Paint,
    x: Float,
    startY: Float,
    maxWidth: Float,
    lineHeight: Float,
    maxLines: Int
): Float {
    var y = startY
    var remaining = text.replace('\n', ' ').trim()
    var line = 0
    while (remaining.isNotEmpty() && line < maxLines) {
        if (paint.measureText(remaining) <= maxWidth) {
            canvas.drawText(remaining, x, y, paint)
            return y + lineHeight
        }
        var count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
        if (line == maxLines - 1) {
            canvas.drawText(fit(remaining, paint, maxWidth), x, y, paint)
            return y + lineHeight
        }
        if (count < remaining.length && remaining[count] != ' ') {
            val space = remaining.lastIndexOf(' ', count - 1)
            if (space > 0) count = space
        }
        canvas.drawText(remaining.substring(0, count).trimEnd(), x, y, paint)
        remaining = remaining.substring(count).trimStart()
        y += lineHeight
        line++
    }
    return y
}

private fun writePdf(account: Account, out: OutputStream) {
    val doc = PdfDocument()
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF0B1F1A.toInt()
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00745D.toInt()
        textSize = 11f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF111111.toInt()
        textSize = 10f
    }
    val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF111111.toInt()
        textSize = 9.5f
    }
    val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF111111.toInt()
        textSize = 9.5f
    }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF5F6B66.toInt()
        textSize = 9.5f
    }
    val tablePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00745D.toInt()
        textSize = 9f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD5DDD9.toInt()
        strokeWidth = 0.8f
    }
    val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF3F7F5.toInt()
        style = Paint.Style.FILL
    }
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF5F6B66.toInt()
        textSize = 8.5f
    }

    var pageNo = 0
    var page: PdfDocument.Page? = null
    var canvas: Canvas? = null
    var y = 0f

    fun drawTableHeader(c: Canvas, top: Float): Float {
        val base = top + 10f
        c.drawText(t("Fecha", "Date"), MARGIN, base, tablePaint)
        c.drawText(t("Título", "Title"), X_TITLE, base, tablePaint)
        c.drawText(t("Sección", "Section"), X_SECTION, base, tablePaint)
        val amountLabel = t("Importe", "Amount")
        c.drawText(amountLabel, PAGE_W - MARGIN - tablePaint.measureText(amountLabel), base, tablePaint)
        c.drawLine(MARGIN, top + 15f, PAGE_W - MARGIN, top + 15f, linePaint)
        return top + 23f
    }

    fun startPage(first: Boolean) {
        pageNo++
        val p = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
        page = p
        val c = p.canvas
        canvas = c
        if (first) {
            val brand = "Mokai"
            val brandWidth = headPaint.measureText(brand)
            y = 58f
            c.drawText(brand, PAGE_W - MARGIN - brandWidth, y, headPaint)
            c.drawText(fit(account.name, titlePaint, CONTENT_W - brandWidth - 12f), MARGIN, y, titlePaint)
            y += 20f
            val meta = "${account.label} · ${t("Creada", "Created")} ${account.date.display()} · ${t("Moneda", "Currency")}: ${account.currency}"
            c.drawText(fit(meta, mutedPaint, CONTENT_W), MARGIN, y, mutedPaint)
            y += 15f
            val summary = "${t("Saldo", "Balance")}: ${money(account.balance, false, account.currency)}   " +
                "${t("Total", "Total")}: ${money(account.total, false, account.currency)}   " +
                "${t("Movimientos", "Movements")}: ${account.entries.size}"
            c.drawText(fit(summary, bodyPaint, CONTENT_W), MARGIN, y, bodyPaint)
            y += 14f
            if (account.note.isNotBlank()) {
                y = drawWrapped(c, account.note.trim(), mutedPaint, MARGIN, y, CONTENT_W, 13f, 4)
            }
            y += 2f
            c.drawLine(MARGIN, y, PAGE_W - MARGIN, y, linePaint)
            y += 10f
            y = drawTableHeader(c, y)
        } else {
            y = MARGIN + 8f
            c.drawText(fit("${account.name} · ${t("Continuación", "Continued")}", headPaint, CONTENT_W), MARGIN, y, headPaint)
            y += 12f
            c.drawLine(MARGIN, y, PAGE_W - MARGIN, y, linePaint)
            y += 10f
            y = drawTableHeader(c, y)
        }
    }

    fun endPage() {
        val p = page ?: return
        p.canvas.drawText(t("Página $pageNo", "Page $pageNo"), MARGIN, PAGE_H - 24f, footerPaint)
        doc.finishPage(p)
        page = null
        canvas = null
    }

    fun nextPage() {
        endPage()
        startPage(false)
    }

    try {
        startPage(true)
        val sorted = account.entries.sortedWith(compareByDescending<Entry> { it.date })
        if (sorted.isEmpty()) {
            val c = canvas!!
            c.drawText(t("Sin movimientos", "No movements"), MARGIN, y + 4f, mutedPaint)
            y += ROW_H
        } else {
            sorted.forEachIndexed { index, entry ->
                if (y + ROW_H > PAGE_H - 40f) nextPage()
                val c = canvas!!
                if (index % 2 == 1) {
                    c.drawRect(MARGIN - 4f, y - 1f, PAGE_W - MARGIN + 4f, y + ROW_H - 3f, stripePaint)
                }
                val base = y + 11f
                c.drawText(fit(entry.date.display(), smallPaint, 60f), MARGIN, base, smallPaint)
                c.drawText(
                    fit(entry.title.ifBlank { t("Sin título", "Untitled") }, smallPaint, 176f),
                    X_TITLE,
                    base,
                    smallPaint
                )
                c.drawText(fit(entry.section.ifBlank { "—" }, smallPaint, 128f), X_SECTION, base, smallPaint)
                val amount = if (entry.amount < 0) {
                    "-" + money(abs(entry.amount), false, account.currency)
                } else {
                    money(entry.amount, false, account.currency)
                }
                val shown = fit(amount, amountPaint, 128f)
                c.drawText(shown, PAGE_W - MARGIN - amountPaint.measureText(shown), base, amountPaint)
                y += ROW_H
            }
        }
        endPage()
        doc.writeTo(out)
        out.flush()
    } finally {
        doc.close()
    }
}

private fun csvCell(value: String): String {
    val trimmed = value.trimStart()
    val risky = (value.isNotEmpty() && value[0] in "=+-@\t\r\n") ||
        (trimmed.isNotEmpty() && trimmed[0] in "=+-@\t\r\n")
    val safe = if (risky) "'$value" else value
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

private fun csvNumber(value: Long, currency: String): String {
    val raw = plainMoney(value, currency).trim()
    return if (raw.matches(Regex("-?[0-9]+(\\.[0-9]+)?"))) raw else csvCell(raw)
}

private fun writeCsv(account: Account, out: OutputStream) {
    val currency = account.currency
    val header = listOf(
        t("Fecha", "Date"),
        t("Cuenta", "Account"),
        t("Tipo", "Type"),
        t("Título", "Title"),
        t("Sección", "Section"),
        t("Importe", "Amount"),
        t("Moneda", "Currency")
    ).joinToString(",") { csvCell(it) }
    val lines = buildList {
        add(header)
        account.entries.sortedWith(compareByDescending<Entry> { it.date }).forEach { entry ->
            add(
                listOf(
                    csvCell(entry.date.toString()),
                    csvCell(account.name),
                    csvCell(account.label),
                    csvCell(entry.title),
                    csvCell(entry.section),
                    csvNumber(entry.amount, currency),
                    csvCell(currency)
                ).joinToString(",")
            )
        }
    }
    out.write((lines.joinToString("\r\n") + "\r\n").toByteArray(Charsets.UTF_8))
    out.flush()
}
