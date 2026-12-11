/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.mods

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.ui.component.PreferenceEntry
import moe.rukamori.archivetune.ui.component.PreferenceGroup
import moe.rukamori.archivetune.ui.settings.SettingsDimensions

@Composable
internal fun ModsActionsSection(
    isBusy: Boolean,
    onInstallClick: () -> Unit,
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PreferenceGroup(modifier = modifier) {
        item {
            PreferenceEntry(
                title = { Text(stringResource(R.string.mods_install)) },
                description = stringResource(R.string.mods_install_desc),
                icon = { Icon(painterResource(R.drawable.add), contentDescription = null) },
                onClick = onInstallClick,
                isEnabled = !isBusy,
            )
        }
        item {
            PreferenceEntry(
                title = { Text(stringResource(R.string.style_studio_title)) },
                description = stringResource(R.string.mods_studio_entry_desc),
                icon = { Icon(painterResource(R.drawable.lyrics), contentDescription = null) },
                onClick = onOpenStudio,
                showChevron = true,
            )
        }
    }
}

/** "Off" and, while one is applied, the studio style. Selection is a trailing checkmark (YDS 5.4). */
@Composable
internal fun ModsActiveSection(
    isOff: Boolean,
    customStyleName: String?,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PreferenceGroup(title = stringResource(R.string.mods_active), modifier = modifier) {
        item {
            SelectableModRow(
                title = stringResource(R.string.mods_off),
                description = stringResource(R.string.mods_off_desc),
                selected = isOff,
                onClick = onTurnOff,
            )
        }
        item(visible = customStyleName != null) {
            SelectableModRow(
                title = stringResource(R.string.mods_custom),
                description =
                    stringResource(
                        R.string.mods_custom_desc,
                        customStyleName?.ifBlank { stringResource(R.string.mods_untitled_style) }.orEmpty(),
                    ),
                selected = true,
                onClick = {},
            )
        }
    }
}

@Composable
internal fun ModsInstalledSection(
    list: ModPackListState,
    onActivate: (ModPackUiModel) -> Unit,
    onExport: (ModPackUiModel) -> Unit,
    onDelete: (ModPackUiModel) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PreferenceGroup(title = stringResource(R.string.mods_installed), modifier = modifier) {
        when (list) {
            ModPackListState.Loading -> Unit
            ModPackListState.Empty ->
                item {
                    PreferenceEntry(
                        title = { Text(stringResource(R.string.mods_empty_title)) },
                        description = stringResource(R.string.mods_empty),
                    )
                }
            ModPackListState.Error ->
                item {
                    PreferenceEntry(
                        title = { Text(stringResource(R.string.mods_load_failed)) },
                        description = stringResource(R.string.retry),
                        onClick = onRetry,
                    )
                }
            is ModPackListState.Success ->
                list.packs.forEach { pack ->
                    item {
                        ModPackRow(
                            pack = pack,
                            onActivate = { onActivate(pack) },
                            onExport = { onExport(pack) },
                            onDelete = { onDelete(pack) },
                        )
                    }
                }
        }
    }
}

@Composable
private fun ModPackRow(
    pack: ModPackUiModel,
    onActivate: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val versionLine =
        if (pack.author.isNotBlank()) {
            stringResource(R.string.mods_version_by, pack.version, pack.author)
        } else {
            stringResource(R.string.mods_version, pack.version)
        }
    SelectableModRow(
        title = pack.name,
        description = versionLine,
        selected = pack.isActive,
        onClick = onActivate,
        details = {
            if (pack.description.isNotBlank()) {
                Text(
                    text = pack.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (pack.hasScript) {
                Text(
                    text = stringResource(R.string.mods_has_script),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        },
        menu = {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert),
                        contentDescription = stringResource(R.string.mods_options, pack.name),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.mods_export)) },
                        onClick = {
                            menuOpen = false
                            onExport()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        },
    )
}

/** A kit preference row used as a single-choice option: whole row pressable, checkmark when selected. */
@Composable
private fun SelectableModRow(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    details: (@Composable () -> Unit)? = null,
    menu: (@Composable () -> Unit)? = null,
) {
    PreferenceEntry(
        modifier = Modifier.semantics { this.selected = selected },
        title = { Text(title) },
        description = description,
        content = details,
        onClick = onClick,
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected) {
                    Icon(
                        painter = painterResource(R.drawable.check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = SettingsDimensions.SpaceXS).size(SettingsDimensions.RowIconInnerSize),
                    )
                }
                menu?.invoke()
            }
        },
    )
}
