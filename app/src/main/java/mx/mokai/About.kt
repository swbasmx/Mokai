@file:OptIn(ExperimentalMaterial3Api::class)

package mx.mokai

import android.content.Intent
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun AboutSettings() {
    var open by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ListItem(
        headlineContent = { Text(t("Acerca de Mokai", "About Mokai")) },
        supportingContent = { Text(t("Versión, código y licencias", "Version, code, and licenses")) },
        leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
        modifier = Modifier.clickable { open = true }
    )

    if (!open) return

    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    val appIcon = remember(context) {
        runCatching { context.packageManager.getApplicationIcon(context.packageName) }.getOrNull()
    }

    fun openLink(url: String) {
        val ok = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.isSuccess
        error = if (ok) null else t(
            "No se encontró un navegador para abrir el enlace.",
            "No browser was found to open the link."
        )
    }

    ModalBottomSheet(
        onDismissRequest = { open = false },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(64.dp)
                ) {
                    if (appIcon != null) {
                        AndroidView(
                            factory = { ctx ->
                                ImageView(ctx).apply {
                                    scaleType = ImageView.ScaleType.FIT_CENTER
                                    setImageDrawable(appIcon)
                                    contentDescription = null
                                    importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                                }
                            },
                            modifier = Modifier.padding(8.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.padding(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mokai",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "1.2.0 · swbasmx",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = t("Finanzas personales, claras y tuyas.", "Personal finance, clear and yours."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (error != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            AboutAction(
                icon = Icons.Rounded.Code,
                label = t("Código fuente", "Source code"),
                supporting = "github.com/swbasmx/Mokai",
                onClick = { openLink("https://github.com/swbasmx/Mokai") }
            )
            AboutAction(
                icon = Icons.Rounded.Update,
                label = t("Versiones", "Releases"),
                supporting = t("Descargas y novedades", "Downloads and what's new"),
                onClick = { openLink("https://github.com/swbasmx/Mokai/releases/latest") }
            )
            AboutAction(
                icon = Icons.Rounded.Report,
                label = t("Reportar un problema", "Report an issue"),
                supporting = t("Errores o sugerencias", "Bugs or suggestions"),
                onClick = { openLink("https://github.com/swbasmx/Mokai/issues") }
            )
            AboutAction(
                icon = Icons.Rounded.History,
                label = t("Cambios", "Changelog"),
                supporting = "CHANGELOG.md",
                onClick = { openLink("https://github.com/swbasmx/Mokai/blob/main/CHANGELOG.md") }
            )
            AboutAction(
                icon = Icons.Rounded.Policy,
                label = t("Privacidad", "Privacy"),
                supporting = "PRIVACY.md",
                onClick = { openLink("https://github.com/swbasmx/Mokai/blob/main/PRIVACY.md") }
            )
            AboutAction(
                icon = Icons.Rounded.Description,
                label = t("Licencia", "License"),
                supporting = "LICENSE",
                onClick = { openLink("https://github.com/swbasmx/Mokai/blob/main/LICENSE") }
            )
        }
    }
}

@Composable
private fun AboutAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    supporting: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = { Text(supporting) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = {
            Icon(
                Icons.Rounded.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    )
}
