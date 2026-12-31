@file:OptIn(ExperimentalMaterial3Api::class)

package mx.mokai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

private enum class Filter(val kind: Kind?) {
    ALL(null),
    DEBT(Kind.DEBT),
    PROJECT(Kind.PROJECT),
    SAVING(Kind.SAVING)
}

private val FILTERS: List<Filter> = Filter.values().toList()
private val KINDS: List<Kind> = Kind.values().toList()
private const val SORT_COUNT = 5
private const val DEFAULT_CURRENCY = "MXN"
private val DIACRITICS = Regex("\\p{M}+")

private data class Totals(
    val savings: Long,
    val investment: Long,
    val owed: Long,
    val lent: Long
)

private fun Filter.label(): String = when (this) {
    Filter.ALL -> t("Todas", "All")
    Filter.DEBT -> t("Deudas", "Debts")
    Filter.PROJECT -> t("Inversiones", "Investments")
    Filter.SAVING -> t("Ahorros", "Savings")
}

private fun Kind.title(): String = when (this) {
    Kind.DEBT -> t("Deuda", "Debt")
    Kind.PROJECT -> t("Inversión", "Investment")
    Kind.SAVING -> t("Ahorro", "Savings")
}

private fun Kind.descriptionText(): String = when (this) {
    Kind.DEBT -> t("Registra lo que debes o lo que te deben.", "Record what you owe or what others owe you.")
    Kind.PROJECT -> t("Da seguimiento al capital de tus proyectos.", "Track the capital in your projects.")
    Kind.SAVING -> t("Crea fondos y metas para lo que quieres lograr.", "Create funds and goals for what you want to achieve.")
}

private fun accountLabel(account: Account): String = when {
    account.kind == Kind.DEBT && account.owedToMe -> t("Me deben", "Owed to me")
    account.kind == Kind.DEBT -> t("Debo", "I owe")
    else -> account.kind.title()
}

private val Kind.icon: ImageVector
    get() = when (this) {
        Kind.DEBT -> Icons.Rounded.CreditCard
        Kind.PROJECT -> Icons.Rounded.TrendingUp
        Kind.SAVING -> Icons.Rounded.Savings
    }

private fun normalizeText(value: String): String =
    Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(DIACRITICS, "")

private fun matchesQuery(account: Account, needle: String): Boolean {
    if (needle.isEmpty()) return true
    return normalizeText(account.name).contains(needle) ||
        normalizeText(account.label).contains(needle) ||
        normalizeText(account.note).contains(needle) ||
        normalizeText(account.currency).contains(needle)
}

private fun currencyOf(account: Account): String =
    account.currency.trim().uppercase(Locale.ROOT).ifEmpty { DEFAULT_CURRENCY }

private fun totalsOf(accounts: List<Account>): Map<String, Totals> {
    val grouped = accounts.filter { !it.archived }.groupBy { currencyOf(it) }
    val ordered = grouped.keys.sortedWith(
        compareBy<String> { if (it == DEFAULT_CURRENCY) 0 else 1 }.thenBy { it }
    )
    val result = linkedMapOf<String, Totals>()
    ordered.forEach { currency ->
        var savings = 0L
        var investment = 0L
        var owed = 0L
        var lent = 0L
        grouped.getValue(currency).forEach { account ->
            when {
                account.kind == Kind.SAVING -> savings += account.balance
                account.kind == Kind.PROJECT -> investment += account.balance
                account.owedToMe -> lent += account.balance
                else -> owed += account.balance
            }
        }
        result[currency] = Totals(savings = savings, investment = investment, owed = owed, lent = lent)
    }
    return result
}

private fun comparatorOf(book: Book): Comparator<Account> {
    val order = book.accounts.withIndex().associate { it.value.id to it.index }
    val sort = book.sort.coerceIn(0, SORT_COUNT - 1)
    if (sort == 3) {
        val balance = if (book.reverse) {
            compareByDescending<Account> { it.balance }
        } else {
            compareBy<Account> { it.balance }
        }
        return compareBy<Account> { currencyOf(it) }
            .then(compareByDescending<Account> { it.pinned })
            .then(balance)
            .thenBy { normalizeText(it.name) }
            .thenBy { it.id }
    }
    val base: Comparator<Account> = when (sort) {
        1 -> compareBy<Account> { it.date }.thenBy { normalizeText(it.name) }.thenBy { it.id }
        2 -> compareBy<Account> { normalizeText(it.name) }.thenBy { it.date }.thenBy { it.id }
        4 -> compareBy<Account> { it.kind.ordinal }.thenBy { normalizeText(it.name) }.thenBy { it.id }
        else -> compareBy<Account> { order[it.id] ?: Int.MAX_VALUE }.thenBy { it.id }
    }
    val directed = if (book.reverse) base.reversed() else base
    return compareByDescending<Account> { it.pinned }.then(directed)
}

@Composable
fun Home(book: Book, change: (Book) -> Unit, open: (Account) -> Unit, create: (Kind) -> Unit, edit: (Account) -> Unit = { open(it) }, delete: (Account) -> Unit = {}) {
    var query by rememberSaveable { mutableStateOf("") }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var filterIndex by rememberSaveable { mutableStateOf(0) }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filter = FILTERS.getOrElse(filterIndex) { Filter.ALL }
    val hidden = book.hidden
    val active = remember(book.accounts) { book.accounts.filter { !it.archived } }
    val totals = remember(book.accounts) { totalsOf(book.accounts) }
    val needle = normalizeText(query)
    val comparator = remember(book.accounts, book.sort, book.reverse) { comparatorOf(book) }
    val visible = remember(book.accounts, filter, needle, comparator) {
        active.filter { account ->
            (filter.kind == null || account.kind == filter.kind) && matchesQuery(account, needle)
        }.sortedWith(comparator)
    }

    val margin = when(book.density) { 0 -> 12.dp; 2 -> 20.dp; else -> 16.dp }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = if (book.grid) GridCells.Adaptive(minSize = 136.dp) else GridCells.Fixed(1),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = margin, end = margin, top = 8.dp, bottom = 116.dp),
            horizontalArrangement = Arrangement.spacedBy(if (book.grid) 12.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(if (book.grid) 12.dp else 8.dp)
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                HomeHeader(
                    book = book,
                    query = query,
                    showSearch = showSearch,
                    onQueryChange = { query = it },
                    onShowSearch = { showSearch = it },
                    onCloseSearch = {
                        query = ""
                        showSearch = false
                    },
                    onToggleHidden = { change(book.copy(hidden = !book.hidden)) }
                )
            }
            if (book.summary) {
                item(key = "summary", span = { GridItemSpan(maxLineSpan) }) {
                    SummaryCard(totals = totals, hidden = hidden)
                }
            }
            item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
                FilterRow(
                    filter = filter,
                    onFilter = { filterIndex = it.ordinal }
                )
            }
            item(key = "accountsBar", span = { GridItemSpan(maxLineSpan) }) {
                AccountsBar(
                    activeCount = active.size,
                    book = book,
                    onSort = { change(book.copy(sort = it)) },
                    onReverse = { change(book.copy(reverse = !book.reverse)) },
                    onToggleGrid = { change(book.copy(grid = !book.grid)) }
                )
            }
            if (visible.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        hasAccounts = active.isNotEmpty(),
                        onClear = {
                            query = ""
                            showSearch = false
                            filterIndex = Filter.ALL.ordinal
                        }
                    )
                }
            } else {
                items(
                    items = visible,
                    key = { it.id },
                    span = { GridItemSpan(if (book.grid) 1 else maxLineSpan) }
                ) { account ->
                    HomeAccount(account, book, edit, delete) { open(account) }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 16.dp),
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(t("Añadir", "Add")) }
        )
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState
        ) {
            AddSheetContent(
                onCreate = { kind ->
                    showSheet = false
                    create(kind)
                }
            )
        }
    }
}

@Composable
private fun HomeHeader(
    book: Book,
    query: String,
    showSearch: Boolean,
    onQueryChange: (String) -> Unit,
    onShowSearch: (Boolean) -> Unit,
    onCloseSearch: () -> Unit,
    onToggleHidden: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(showSearch) {
        if (showSearch) runCatching { focusRequester.requestFocus() }
    }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Mokai",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            FilledTonalIconButton(onClick = onToggleHidden) {
                Icon(
                    imageVector = if (book.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (book.hidden) {
                        t("Mostrar importes", "Show amounts")
                    } else {
                        t("Ocultar importes", "Hide amounts")
                    }
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(
                onClick = {
                    if (showSearch) onCloseSearch() else onShowSearch(true)
                }
            ) {
                Icon(
                    imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (showSearch) {
                        t("Cerrar búsqueda", "Close search")
                    } else {
                        t("Buscar cuentas", "Search accounts")
                    }
                )
            }
        }
        if (showSearch) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                placeholder = { Text(t("Buscar cuentas", "Search accounts")) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = onCloseSearch) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = t("Cerrar y limpiar búsqueda", "Close and clear search")
                        )
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge
            )
        }
    }
}

@Composable
private fun SummaryCard(totals: Map<String, Totals>, hidden: Boolean) {
    val currencies = remember(totals) {
        totals.keys.toList().ifEmpty { listOf(DEFAULT_CURRENCY) }
    }
    var selectedCurrency by rememberSaveable { mutableStateOf("") }
    val currency = selectedCurrency.takeIf { it in currencies } ?: currencies.first()
    val current = totals[currency] ?: Totals(0L, 0L, 0L, 0L)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = t("Totales activos", "Active totals"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            if (currencies.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currencies.forEach { option ->
                        FilterChip(
                            selected = option == currency,
                            onClick = { selectedCurrency = option },
                            label = { Text(option) },
                            shape = CircleShape
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryTile(
                    icon = Icons.Rounded.Savings,
                    label = t("Ahorro", "Savings"),
                    value = money(current.savings, hidden, currency),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                SummaryTile(
                    icon = Icons.Rounded.TrendingUp,
                    label = t("Inversión", "Investment"),
                    value = money(current.investment, hidden, currency),
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryTile(
                    icon = Icons.Rounded.CreditCard,
                    label = t("Debo", "I owe"),
                    value = money(current.owed, hidden, currency),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                SummaryTile(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    label = t("Me deben", "Owed to me"),
                    value = money(current.lent, hidden, currency),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SummaryTile(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val valueStyle = when {
        value.length > 14 -> MaterialTheme.typography.labelMedium
        value.length > 11 -> MaterialTheme.typography.labelLarge
        else -> MaterialTheme.typography.titleSmall
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = valueStyle,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FilterRow(filter: Filter, onFilter: (Filter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FILTERS.forEach { option ->
            FilterChip(
                selected = option == filter,
                onClick = { onFilter(option) },
                label = { Text(option.label()) },
                shape = CircleShape,
                leadingIcon = if (option == filter) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun AccountsBar(
    activeCount: Int,
    book: Book,
    onSort: (Int) -> Unit,
    onReverse: () -> Unit,
    onToggleGrid: () -> Unit
) {
    var sortExpanded by rememberSaveable { mutableStateOf(false) }
    val selectedSort = book.sort.coerceIn(0, SORT_COUNT - 1)
    val sortLabels = listOf(
        t("Actividad reciente", "Recent activity"),
        t("Fecha de creación", "Creation date"),
        t("Nombre", "Name"),
        t("Saldo", "Balance"),
        t("Tipo", "Type")
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = t("Mis cuentas", "My accounts"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$activeCount",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(4.dp))
        Box {
            FilledTonalIconButton(onClick = { sortExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.Sort,
                    contentDescription = t("Ordenar cuentas", "Sort accounts")
                )
            }
            DropdownMenu(
                expanded = sortExpanded,
                onDismissRequest = { sortExpanded = false }
            ) {
                sortLabels.forEachIndexed { index, label ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        leadingIcon = {
                            if (selectedSort == index) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        onClick = {
                            onSort(index)
                            sortExpanded = false
                        }
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DropdownMenuItem(
                    text = {
                        Text(
                            if (book.reverse) {
                                t("Orden invertido", "Reversed order")
                            } else {
                                t("Orden normal", "Normal order")
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (book.reverse) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        onReverse()
                        sortExpanded = false
                    }
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        FilledTonalIconButton(onClick = onToggleGrid) {
            Icon(
                imageVector = if (book.grid) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                contentDescription = if (book.grid) {
                    t("Ver como lista", "View as list")
                } else {
                    t("Ver como cuadrícula", "View as grid")
                }
            )
        }
    }
}

@Composable
private fun EmptyState(hasAccounts: Boolean, onClear: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (hasAccounts) Icons.Rounded.Search else Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (hasAccounts) t("Sin resultados", "No results") else t("Aún no hay cuentas", "No accounts yet"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (hasAccounts) {
                t("Cambia el filtro o prueba con otra búsqueda.", "Change the filter or try another search.")
            } else {
                t(
                    "Toca Añadir para registrar tu primera deuda, inversión o ahorro.",
                    "Tap Add to record your first debt, investment or savings."
                )
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (hasAccounts) {
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onClear) {
                Text(t("Limpiar búsqueda y filtros", "Clear search and filters"))
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HomeAccount(account: Account, book: Book, onEdit: (Account) -> Unit, onDelete: (Account) -> Unit, onOpen: () -> Unit) {
    var expanded by remember(account.id) { mutableStateOf(false) }
    var confirmDelete by remember(account.id) { mutableStateOf(false) }
    val quick = LocalQuickAccount.current
    val label = t("Acciones rápidas", "Quick actions")
    val motion = LocalCoverMotion.current
    val bounds = remember { arrayOfNulls<androidx.compose.ui.geometry.Rect>(1) }
    val thumbnail = Modifier.onGloballyPositioned { bounds[0] = it.boundsInRoot() }
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).combinedClickable(
        role = Role.Button, onLongClickLabel = if (book.gestures) label else null,
        onLongClick = if (book.gestures) ({ expanded = true }) else null,
        onClick = { motion.origin = bounds[0]?.let { account.id to it }; onOpen() }
    )) {
        if (book.grid) AccountTile(account,book.hidden,thumbnail) else AccountRow(account,book.hidden,thumbnail)
        Box(Modifier.align(if (book.grid) Alignment.TopEnd else Alignment.CenterEnd)) {
            IconButton(onClick = { expanded = true }) {
                Surface(shape = CircleShape, color = if (book.grid) MaterialTheme.colorScheme.surface else Color.Transparent) {
                    Icon(Icons.Rounded.MoreVert, "$label: ${account.name}", Modifier.padding(4.dp))
                }
            }
            DropdownMenu(expanded, { expanded = false }) {
                if (account.kind != Kind.PROJECT) DropdownMenuItem(text = {
                    Text(when {
                        account.kind == Kind.SAVING -> t("Retirar", "Withdraw")
                        account.owedToMe -> t("Cobrar", "Collect")
                        else -> t("Abonar", "Pay")
                    })
                }, enabled = account.balance > 0, leadingIcon = {
                    Icon(if (account.kind == Kind.SAVING) Icons.Rounded.Savings else Icons.Rounded.CreditCard, contentDescription = null)
                }, onClick = { expanded = false; quick(account,true) })
                DropdownMenuItem(text = { Text(movementTitle(account,false,"")) }, leadingIcon = {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                }, onClick = { expanded = false; quick(account,false) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DropdownMenuItem(text = { Text(t("Editar cuenta", "Edit account")) }, leadingIcon = {
                    Icon(Icons.Rounded.Edit, contentDescription = null)
                }, onClick = { expanded = false; onEdit(account) })
                DropdownMenuItem(text = { Text(t("Eliminar cuenta", "Delete account"), color = MaterialTheme.colorScheme.error) }, leadingIcon = {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                }, onClick = { expanded = false; confirmDelete = true })
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(t("¿Eliminar cuenta?", "Delete account?")) },
            text = { Text(t("«${account.name}» se moverá a la papelera por 30 días.", "\"${account.name}\" will be moved to the trash for 30 days.")) },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(t("Cancelar", "Cancel")) } },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(account)
                }) { Text(t("Eliminar", "Delete"), color = MaterialTheme.colorScheme.error) }
            }
        )
    }
}

@Composable
private fun AccountRow(account: Account, hidden: Boolean, thumbnail: Modifier) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .padding(start = 4.dp, end = 48.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Cover(account, thumbnail.size(when(LocalBook.current.density) { 0 -> 48.dp; 2 -> 64.dp; else -> 56.dp }))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (account.pinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = t("Fijada", "Pinned"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = accountLabel(account),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (account.goal > 0L) {
                Spacer(Modifier.height(8.dp))
                GoalProgress(account = account, hidden = hidden)
            }
        }
        Spacer(Modifier.width(10.dp))
        val amount = money(account.balance, hidden, account.currency)
        Text(
            text = amount,
            style = if (amount.length > 12) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AccountTile(account: Account, hidden: Boolean, thumbnail: Modifier) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .padding(bottom = 6.dp)
    ) {
        Cover(account, thumbnail.fillMaxWidth().aspectRatio(1f))
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (account.pinned) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = t("Fijada", "Pinned"),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = account.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = accountLabel(account),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Spacer(Modifier.height(2.dp))
        val amount = money(account.balance, hidden, account.currency)
        Text(
            text = amount,
            style = if (amount.length > 12) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        if (account.goal > 0L) {
            Spacer(Modifier.height(8.dp))
            GoalProgress(
                account = account,
                hidden = hidden,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
private fun GoalProgress(account: Account, hidden: Boolean, modifier: Modifier = Modifier) {
    val goal = account.goal
    if (goal <= 0L) return
    val rawRatio = account.balance.toDouble() / goal.toDouble()
    val ratio = rawRatio.coerceIn(0.0, 1.0).toFloat()
    val percent = account.progressPercent() ?: return
    Column(modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round
        )
        Spacer(Modifier.height(4.dp))
        val goalText = money(goal, hidden, account.currency)
        Text(
            text = if (hidden) {
                t("Meta $goalText", "Goal $goalText")
            } else {
                t("Meta $goalText · $percent%", "Goal $goalText · $percent%")
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AddSheetContent(onCreate: (Kind) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
    ) {
        Text(
            text = t("Añadir cuenta", "Add account"),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = t("Elige qué tipo de registro quieres crear.", "Choose the kind of record you want to create."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        KINDS.forEachIndexed { index, kind ->
            SheetOption(kind = kind, onClick = { onCreate(kind) })
            if (index < KINDS.lastIndex) {
                Spacer(Modifier.height(4.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SheetOption(kind: Kind, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(46.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = kind.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = kind.title(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = kind.descriptionText(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun Settings(book: Book, change: (Book) -> Unit, open: (Account) -> Unit) {
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val archived = remember(book.accounts) {
        book.accounts.filter { it.archived }.sortedBy { normalizeText(it.name) }
    }
    val themeOptions = listOf(
        t("Sistema", "System"),
        t("Claro", "Light"),
        t("Oscuro", "Dark")
    )
    val selectedTheme = book.theme.coerceIn(0, 2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp)
    ) {
        Text(
            text = t("Ajustes", "Settings"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = t("Personaliza tu biblioteca y tu privacidad.", "Customize your library and privacy."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionTitle(t("Apariencia", "Appearance"))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = t("Tema", "Theme"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = t(
                        "Sistema sigue la configuración de tu dispositivo.",
                        "System follows your device settings."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    themeOptions.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedTheme == index,
                            onClick = { change(book.copy(theme = index)) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = themeOptions.size),
                            icon = {},
                            label = {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = t("Resumen", "Summary"),
                    description = t(
                        "Muestra los totales por categoría en Inicio.",
                        "Shows totals by category on Home."
                    ),
                    checked = book.summary,
                    onCheckedChange = { change(book.copy(summary = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = t("Colores de portada", "Cover colors"),
                    description = t(
                        "Aplica colores distintivos a las portadas de tus cuentas.",
                        "Applies distinctive colors to your account covers."
                    ),
                    checked = book.photoColors,
                    onCheckedChange = { change(book.copy(photoColors = it)) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        AppearanceSettings(book, change)
        LauncherIconSettings()

        SectionTitle(t("Privacidad y vista", "Privacy and display"))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.padding(16.dp)) {
                ToggleRow(
                    title = t("Ocultar importes", "Hide amounts"),
                    description = t(
                        "Reemplaza los montos por •••• para mostrar la pantalla con discreción.",
                        "Replaces amounts with •••• to show the screen discreetly."
                    ),
                    checked = book.hidden,
                    onCheckedChange = { change(book.copy(hidden = it)) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = t("Vista en cuadrícula", "Grid view"),
                    description = t(
                        "Muestra tus cuentas como portadas; desactívalo para verlas en filas.",
                        "Shows your accounts as covers; turn it off to see them in rows."
                    ),
                    checked = book.grid,
                    onCheckedChange = { change(book.copy(grid = it)) }
                )
            }
        }

        SectionTitle(t("Seguridad", "Security"))
        SecuritySettings(book, change)
        ToggleRow(t("Gestos", "Gestures"), t("Desliza para repetir o eliminar. Mantén pulsada una cuenta para ver acciones.", "Swipe to repeat or delete. Hold an account for quick actions."),book.gestures) { change(book.copy(gestures = it)) }

        SectionTitle(t("Datos y preferencias", "Data and preferences"))
        BackupSettings(book, change)
        AutoBackupSettings()
        LanguageSettings(book, change)
        TrashSettings(book, change)

        SectionTitle(t("Cuentas archivadas", "Archived accounts"))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (archived.isNotEmpty()) {
                                Modifier.toggleable(
                                    value = showArchived,
                                    role = Role.Button,
                                    onValueChange = { showArchived = it }
                                )
                            } else {
                                Modifier
                            }
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Archive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (archived.isEmpty()) {
                                t("Sin cuentas archivadas", "No archived accounts")
                            } else {
                                "${archived.size} " + if (archived.size == 1) {
                                    t("cuenta archivada", "archived account")
                                } else {
                                    t("cuentas archivadas", "archived accounts")
                                }
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (archived.isEmpty()) {
                                t(
                                    "Cuando archives una cuenta aparecerá aquí.",
                                    "When you archive an account, it will appear here."
                                )
                            } else if (showArchived) {
                                t("Toca para ocultarlas.", "Tap to hide them.")
                            } else {
                                t("Toca para verlas y abrirlas.", "Tap to view and open them.")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (archived.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = if (showArchived) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (showArchived && archived.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    archived.forEachIndexed { index, account ->
                        ArchivedRow(
                            account = account,
                            hidden = book.hidden,
                            onOpen = { open(account) }
                        )
                        if (index < archived.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        SectionTitle(t("Información", "Information"))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = t("Datos locales", "Local data"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = t(
                            "Tus cuentas se guardan únicamente en este dispositivo. Los importes se muestran en la divisa de cada cuenta.",
                            "Your accounts are stored only on this device. Amounts are shown in each account's currency."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AboutSettings()
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp)
    )
}

@Composable
private fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun ArchivedRow(account: Account, hidden: Boolean, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Cover(account, Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = account.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = accountLabel(account),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = money(account.balance, hidden, account.currency),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
