@file:OptIn(ExperimentalMaterial3Api::class)

package mx.mokai

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

@Composable
fun ProjectChips(
    account: Account,
    selected: String,
    select: (String) -> Unit,
    save: (Account) -> Unit
) {
    val sections = account.sections
    val listState = rememberLazyListState()
    var managing by remember { mutableStateOf(false) }

    val accountState = rememberUpdatedState(account)
    val selectState = rememberUpdatedState(select)
    val saveState = rememberUpdatedState(save)

    var creating by remember { mutableStateOf(false) }
    fun createUnique() { managing = false; creating = true }
    if (creating) {
        var draft by remember { mutableStateOf("") }
        val name = draft.trim()
        val exists = sections.any { it.equals(name, true) }
        AlertDialog(onDismissRequest = { creating = false },
            title = { Text(t("Nueva sección", "New section")) },
            text = { androidx.compose.material3.OutlinedTextField(draft, { draft = it }, singleLine = true,
                label = { Text(if (exists) t("Nombre en uso", "Name already used") else t("Nombre", "Name")) }, isError = exists) },
            confirmButton = { TextButton(enabled = name.isNotEmpty() && !exists, onClick = {
                creating = false
                saveState.value(accountState.value.copy(sections = sections + name))
                selectState.value(name)
            }) { Text(t("Crear", "Create")) } },
            dismissButton = { TextButton({ creating = false }) { Text(t("Cancelar", "Cancel")) } })
    }

    val activeIndex = if (selected.isEmpty()) 0 else sections.indexOf(selected) + 1
    LaunchedEffect(selected, sections) {
        if (activeIndex in 0..sections.size) listState.animateScrollToItem(activeIndex)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            item(key = "all") {
                SectionChip(
                    label = t("Todas", "All"),
                    active = selected.isEmpty(),
                    onClick = { select("") },
                    onLongClick = { managing = true }
                )
            }
            items(items = sections, key = { "section:$it" }) { name ->
                SectionChip(
                    label = name,
                    active = selected == name,
                    onClick = { select(name) },
                    onLongClick = { managing = true }
                )
            }
        }
        IconButton(onClick = { createUnique() }) {
            Icon(Icons.Rounded.Add, contentDescription = t("Añadir sección", "Add section"))
        }
        IconButton(onClick = { managing = true }) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = t("Administrar secciones", "Manage sections")
            )
        }
    }

    if (managing) {
        SectionAdmin(
            account = account,
            selected = selected,
            select = select,
            save = save,
            onCreate = { createUnique() },
            onClose = { managing = false }
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SectionChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelLarge,
        color = if (active) colors.onPrimary else colors.onSurface,
        modifier = Modifier.widthIn(max = 200.dp).padding(vertical = 5.dp)
            .clip(RoundedCornerShape(50))
            .background(if (active) colors.primary else colors.surfaceContainerHigh)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick,
                onLongClickLabel = t("Administrar secciones", "Manage sections"))
            .padding(horizontal = 16.dp, vertical = 10.dp))
}

@Composable
private fun SectionAdmin(
    account: Account,
    selected: String,
    select: (String) -> Unit,
    save: (Account) -> Unit,
    onCreate: () -> Unit,
    onClose: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accountState = rememberUpdatedState(account)
    val selectState = rememberUpdatedState(select)
    val saveState = rememberUpdatedState(save)

    val order = remember { mutableStateListOf<String>().apply { addAll(account.sections) } }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var moveTarget by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(account.sections) {
        if (dragging == null) {
            order.clear()
            order.addAll(account.sections)
        }
    }

    fun commit(sections: List<String>, entries: List<Entry> = accountState.value.entries) {
        order.clear()
        order.addAll(sections)
        val cur = accountState.value
        if (sections == cur.sections && entries == cur.entries) return
        saveState.value(cur.copy(sections = sections, entries = entries))
    }

    fun move(from: Int, to: Int) {
        if (from !in order.indices || to !in order.indices) return
        val reordered = order.toMutableList().apply { add(to, removeAt(from)) }
        commit(reordered)
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = t("Secciones", "Sections"),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = onCreate) {
                    Icon(Icons.Rounded.Add, contentDescription = t("Añadir sección", "Add section"))
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(items = order, key = { it }) { name ->
                    val count = account.entries.count { it.section == name }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .zIndex(if (dragging == name) 1f else 0f)
                            .graphicsLayer { translationY = if (dragging == name) dragOffset else 0f }
                            .background(MaterialTheme.colorScheme.surface),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = {
                                            order.clear()
                                            order.addAll(accountState.value.sections)
                                            dragging = name
                                            dragOffset = 0f
                                        },
                                        onDrag = { change, dy ->
                                            change.consume()
                                            dragOffset += dy.y
                                            val step = 58.dp.toPx()
                                            while (true) {
                                                val from = order.indexOf(name)
                                                if (from < 0) break
                                                when {
                                                    dragOffset >= step && from < order.lastIndex -> {
                                                        move(from, from + 1)
                                                        dragOffset -= step
                                                    }
                                                    dragOffset <= -step && from > 0 -> {
                                                        move(from, from - 1)
                                                        dragOffset += step
                                                    }
                                                    else -> break
                                                }
                                            }
                                        },
                                        onDragEnd = { dragging = null; dragOffset = 0f },
                                        onDragCancel = { dragging = null; dragOffset = 0f }
                                    )
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = t("Arrastrar para reordenar", "Drag to reorder"),
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.size(8.dp))
                            Column {
                                Text(
                                    text = name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                if (count > 0) {
                                    Text(
                                        text = "$count ${t("movimientos", "movements")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { renameTarget = name }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "${t("Renombrar", "Rename")} $name",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { moveTarget = name },
                            enabled = account.sections.size > 1
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "${t("Mover movimientos de", "Move movements from")} $name",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { deleteTarget = name }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "${t("Eliminar", "Delete")} $name",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { old ->
        var text by remember(old) { mutableStateOf(old) }
        val name = text.trim()
        val error = when {
            name.isEmpty() -> t("Escribe un nombre", "Enter a name")
            account.sections.filter { it != old }.any { it.equals(name, ignoreCase = true) } ->
                t("Ya existe una sección con ese nombre", "A section with that name already exists")
            else -> null
        }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(t("Renombrar sección", "Rename section")) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(t("Nombre de la sección", "Section name")) },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotEmpty() && error == null,
                    onClick = {
                        renameTarget = null
                        if (name == old) return@TextButton
                        val cur = accountState.value
                        val nextSections = cur.sections.map { if (it == old) name else it }
                        val nextEntries = cur.entries.map { if (it.section == old) it.copy(section = name) else it }
                        if (selected == old) selectState.value(name)
                        commit(nextSections, nextEntries)
                    }
                ) { Text(t("Guardar", "Save")) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(t("Cancelar", "Cancel")) }
            }
        )
    }

    moveTarget?.let { old ->
        val others = account.sections.filter { it != old }
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text(t("Mover movimientos", "Move movements")) },
            text = {
                Column {
                    Text(
                        text = "${t("Mover los movimientos de", "Move movements from")} «$old» ${t("a", "to")}:"
                    )
                    Spacer(Modifier.height(8.dp))
                    if (others.isEmpty()) {
                        Text(
                            text = t("No hay otras secciones.", "There are no other sections."),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                            items(items = others, key = { it }) { target ->
                                TextButton(
                                    onClick = {
                                        moveTarget = null
                                        val cur = accountState.value
                                        val nextSections = cur.sections.filter { it != old }
                                        val nextEntries = cur.entries.map {
                                            if (it.section == old) it.copy(section = target) else it
                                        }
                                        if (selected == old) selectState.value(target)
                                        commit(nextSections, nextEntries)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(text = target, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTarget = null }) { Text(t("Cancelar", "Cancel")) }
            }
        )
    }

    deleteTarget?.let { old ->
        val count = account.entries.count { it.section == old }
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(t("Eliminar sección", "Delete section")) },
            text = {
                Text(
                    text = if (count == 0) {
                        "${t("¿Eliminar la sección", "Delete section")} «$old»?"
                    } else {
                        "${t("¿Eliminar la sección", "Delete section")} «$old» ${t("y sus", "and its")} " +
                            "$count ${t("movimientos?", "movements?")}"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    val cur = accountState.value
                    val nextSections = cur.sections.filter { it != old }
                    val nextEntries = if (count == 0) cur.entries else cur.entries.filterNot { it.section == old }
                    if (selected == old) selectState.value("")
                    commit(nextSections, nextEntries)
                }) { Text(t("Eliminar", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(t("Cancelar", "Cancel")) }
            }
        )
    }
}
