@file:OptIn(ExperimentalMaterial3Api::class)

package mx.mokai

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun AboutSettings() {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    val icon = currentLauncherIcon(context)
    val version = BuildConfig.VERSION_NAME

    ListItem(
        headlineContent = { Text(t("Acerca de Mokai", "About Mokai")) },
        supportingContent = { Text(t("Versión $version", "Version $version")) },
        leadingContent = { LauncherIconPreview(icon = icon, size = 40.dp, corner = 12.dp) },
        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button) { open = true }
    )

    if (!open) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var error by remember { mutableStateOf<String?>(null) }
    val sheetIcon = remember(open) { currentLauncherIcon(context) }

    fun openLink(url: String) {
        val ok = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.isSuccess
        error = if (ok) null else t(
            "No se encontró una app para abrir el enlace.",
            "No app was found to open the link."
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LauncherIconPreview(icon = sheetIcon, size = 72.dp, corner = 20.dp)

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Mokai",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = t("Versión $version", "Version $version"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            val abi = abiLabel(BuildConfig.TARGET_ABI)
            if (abi.isNotBlank()) {
                Text(
                    text = abi,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = t("Por swbasmx", "By swbasmx"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (error != null) {
                Spacer(Modifier.height(16.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                AboutAction(
                    icon = Icons.Rounded.Code,
                    label = t("Código fuente", "Source code"),
                    supporting = "GitHub",
                    onClick = { openLink("https://github.com/swbasmx/Mokai") }
                )
                AboutAction(
                    icon = Icons.Rounded.Update,
                    label = t("Buscar actualizaciones", "Check for updates"),
                    supporting = t("Última versión en GitHub", "Latest release on GitHub"),
                    onClick = { openLink("https://github.com/swbasmx/Mokai/releases/latest") }
                )
                AboutAction(
                    icon = Icons.Rounded.Report,
                    label = t("Reportar un problema", "Report an issue"),
                    supporting = t("Errores o sugerencias", "Bugs or suggestions"),
                    onClick = { openLink("https://github.com/swbasmx/Mokai/issues") }
                )
                AboutAction(
                    icon = Icons.Rounded.Policy,
                    label = t("Privacidad", "Privacy"),
                    supporting = t("Cómo se manejan tus datos", "How your data is handled"),
                    onClick = { openLink("https://github.com/swbasmx/Mokai/blob/main/PRIVACY.md") }
                )
                AboutAction(
                    icon = Icons.Rounded.Description,
                    label = t("Licencia", "License"),
                    supporting = t("Términos de uso", "Terms of use"),
                    onClick = { openLink("https://github.com/swbasmx/Mokai/blob/main/LICENSE") }
                )
            }
        }
    }
}

@Composable
private fun LauncherIconPreview(
    icon: LauncherIconOption,
    size: androidx.compose.ui.unit.Dp,
    corner: androidx.compose.ui.unit.Dp,
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = icon.previewBg),
            contentDescription = null,
            modifier = Modifier.matchParentSize()
        )
        Image(
            painter = painterResource(id = icon.previewFg),
            contentDescription = null,
            modifier = Modifier.matchParentSize()
        )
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
        supportingContent = {
            Text(
                text = supporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingContent = {
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    )
}

private fun abiLabel(abi: String): String = when {
    abi.contains("64", ignoreCase = true) -> t("ARM 64 bits", "ARM 64-bit")
    abi.contains("v7", ignoreCase = true) || abi.contains("armeabi", ignoreCase = true) ->
        t("ARM 32 bits", "ARM 32-bit")
    abi.isBlank() -> ""
    else -> abi
}
