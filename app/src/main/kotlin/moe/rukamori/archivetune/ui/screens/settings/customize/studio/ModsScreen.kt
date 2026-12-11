/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.ActiveModPackIdKey
import moe.rukamori.archivetune.mods.pack.InstalledModPack
import moe.rukamori.archivetune.mods.pack.ModPackCodec
import moe.rukamori.archivetune.mods.pack.ModPacks
import moe.rukamori.archivetune.mods.rememberActiveModStyle
import moe.rukamori.archivetune.ui.component.PreferenceGroupTitle
import moe.rukamori.archivetune.ui.screens.settings.components.YumaSettingsScaffold
import moe.rukamori.archivetune.ui.screens.settings.customize.CustomizeRoutes
import moe.rukamori.archivetune.ui.theme.yumaClickable
import moe.rukamori.archivetune.ui.utils.backToMain
import moe.rukamori.archivetune.utils.rememberPreference

/**
 * Installed mod packs: install a `.yumamod`, choose the one active mod, or turn mods off. A style made in
 * the studio shows up here too, as the "Studio style" entry while it is the active one.
 */
@Composable
fun ModsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val activeStyle = rememberActiveModStyle()
    val (activePackId) = rememberPreference(ActiveModPackIdKey, "")

    var packs by remember { mutableStateOf<List<InstalledModPack>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) { packs = ModPacks.list(context) }

    var pendingExportId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<InstalledModPack?>(null) }

    val installedFormat = stringResource(R.string.mods_installed_toast)
    val deletedFormat = stringResource(R.string.mods_deleted_toast)
    val errorFormat = stringResource(R.string.style_studio_error)
    val exportedText = stringResource(R.string.style_studio_exported)

    fun toast(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }

    val installer =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                ModPacks
                    .install(context, uri)
                    .onSuccess {
                        reload++
                        toast(installedFormat.format(it.manifest.name))
                    }.onFailure { toast(errorFormat.format(it.message ?: "unknown error")) }
            }
        }

    val exporter =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
            val id = pendingExportId
            pendingExportId = null
            if (uri == null || id == null) return@rememberLauncherForActivityResult
            scope.launch {
                ModPacks
                    .export(context, id, uri)
                    .onSuccess { toast(exportedText) }
                    .onFailure { toast(errorFormat.format(it.message ?: "unknown error")) }
            }
        }

    YumaSettingsScaffold(
        title = { Text(stringResource(R.string.mods_title)) },
        onBackClick = navController::navigateUp,
        onBackLongClick = navController::backToMain,
        snackbarHost = { SnackbarHost(snackbar) },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Button(
                onClick = { installer.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(painterResource(R.drawable.add), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.mods_install))
            }
            OutlinedButton(onClick = { navController.navigate(CustomizeRoutes.STYLE_STUDIO) }) {
                Text(stringResource(R.string.mods_open_studio))
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            ModRow(
                title = stringResource(R.string.mods_off),
                subtitle = stringResource(R.string.mods_off_desc),
                selected = activeStyle == null,
                onSelect = { ModPacks.turnOff(context) },
            )
            if (activeStyle != null && activePackId.isBlank()) {
                ModRow(
                    title = stringResource(R.string.mods_custom),
                    subtitle = stringResource(R.string.mods_custom_desc, activeStyle.name.ifBlank { "Custom" }),
                    selected = true,
                    onSelect = {},
                )
            }
        }

        PreferenceGroupTitle(title = stringResource(R.string.mods_installed))
        val list = packs
        if (list != null && list.isEmpty()) {
            Text(
                text = stringResource(R.string.mods_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            list.orEmpty().forEach { pack ->
                val manifest = pack.manifest
                val versionLine =
                    if (manifest.author.isNotBlank()) {
                        stringResource(R.string.mods_version_by, manifest.version, manifest.author)
                    } else {
                        stringResource(R.string.mods_version, manifest.version)
                    }
                ModRow(
                    title = manifest.name.ifBlank { manifest.id },
                    subtitle = versionLine,
                    detail = manifest.description.takeIf { it.isNotBlank() },
                    note = if (pack.hasScript) stringResource(R.string.mods_has_script) else null,
                    selected = activeStyle != null && activePackId == pack.id,
                    onSelect = { ModPacks.activate(context, pack) },
                    menu = { dismiss ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.mods_export)) },
                            onClick = {
                                dismiss()
                                pendingExportId = pack.id
                                exporter.launch("${pack.id}.${ModPackCodec.EXTENSION}")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.mods_delete)) },
                            onClick = {
                                dismiss()
                                pendingDelete = pack
                            },
                        )
                    },
                    menuLabel = stringResource(R.string.mods_options, manifest.name),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    pendingDelete?.let { pack ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.mods_delete_title, pack.manifest.name)) },
            text = { Text(stringResource(R.string.mods_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        scope.launch {
                            if (ModPacks.delete(context, pack.id)) {
                                reload++
                                toast(deletedFormat.format(pack.manifest.name))
                            }
                        }
                    },
                ) { Text(stringResource(R.string.mods_delete)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.style_studio_cancel)) } },
        )
    }
}

@Composable
private fun ModRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit,
    detail: String? = null,
    note: String? = null,
    menu: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    menuLabel: String? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                .semantics {
                    role = Role.RadioButton
                    this.selected = selected
                }
                .yumaClickable(onClick = onSelect)
                .padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (note != null) {
                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
        }
        if (menu != null) {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(painterResource(R.drawable.more_vert), contentDescription = menuLabel)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    menu { menuOpen = false }
                }
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
    }
}
