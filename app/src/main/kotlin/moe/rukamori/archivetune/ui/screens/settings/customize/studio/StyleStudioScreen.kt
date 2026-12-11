/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.mods.pack.ModPackCodec
import moe.rukamori.archivetune.ui.component.TextFieldDialog
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.screens.settings.components.YumaSettingsScaffold
import moe.rukamori.archivetune.ui.utils.backToMain

private val PackMimeTypes = arrayOf("application/zip", "application/octet-stream", "*/*")

/**
 * Coordinator for the lyrics & playbar studio: collects state and messages, owns the system file pickers,
 * and forwards everything else to [StyleStudioViewModel] as intents.
 */
@Composable
fun StyleStudioScreen(
    navController: NavController,
    viewModel: StyleStudioViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onIntent = remember(viewModel) { viewModel::onIntent }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var pendingTarget by rememberSaveable { mutableStateOf<StudioAssetTarget?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.uiEffects.collect { effect ->
            when (effect) {
                is StyleStudioUiEffect.Message -> {
                    val text = effect.argument?.let { context.getString(effect.messageRes, it) } ?: context.getString(effect.messageRes)
                    snackbarHostState.showSnackbar(text)
                }
            }
        }
    }

    val assetPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val target = pendingTarget
            pendingTarget = null
            if (uri != null && target != null) onIntent(StyleStudioUiIntent.AssetPicked(target, uri))
        }
    val exportPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
            if (uri != null) onIntent(StyleStudioUiIntent.Export(uri))
        }
    val importPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) onIntent(StyleStudioUiIntent.Import(uri))
        }

    StyleStudioContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onIntent = onIntent,
        onPickAsset = { target ->
            pendingTarget = target
            assetPicker.launch(target.kind.mimeTypes)
        },
        onExportClick = {
            exportPicker.launch("${ModPackCodec.idFromName(state.draft.name.ifBlank { "my-style" })}.${ModPackCodec.EXTENSION}")
        },
        onImportClick = { importPicker.launch(PackMimeTypes) },
        onBackClick = navController::navigateUp,
        onBackLongClick = navController::backToMain,
    )
}

@Composable
internal fun StyleStudioContent(
    state: StyleStudioUiState,
    snackbarHostState: SnackbarHostState,
    onIntent: (StyleStudioUiIntent) -> Unit,
    onPickAsset: (StudioAssetTarget) -> Unit,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    onBackClick: () -> Unit,
    onBackLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSaveDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        YumaSettingsScaffold(
            title = { Text(stringResource(R.string.style_studio_title)) },
            onBackClick = onBackClick,
            onBackLongClick = onBackLongClick,
            scrollable = false,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            actions = {
                StudioOverflowMenu(
                    onSavePreset = { showSaveDialog = true },
                    onExport = onExportClick,
                    onImport = onImportClick,
                )
            },
        ) { padding ->
            StudioBody(
                state = state,
                topPadding = padding.calculateTopPadding(),
                onIntent = onIntent,
                onPickAsset = onPickAsset,
            )
        }

        if (showSaveDialog) {
            val initialName = state.draft.name.ifBlank { stringResource(R.string.style_studio_default_preset_name) }
            TextFieldDialog(
                title = { Text(stringResource(R.string.style_studio_save_preset)) },
                initialTextFieldValue = TextFieldValue(initialName, TextRange(initialName.length)),
                isInputValid = { it.isNotBlank() && it.length <= ModStyle.MAX_NAME_LENGTH },
                onDone = { name -> onIntent(StyleStudioUiIntent.SavePreset(name)) },
                onDismiss = { showSaveDialog = false },
            )
        }
    }
}

@Composable
private fun StudioOverflowMenu(
    onSavePreset: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.more_vert), contentDescription = stringResource(R.string.style_studio_more))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf(
                R.string.style_studio_save_preset to onSavePreset,
                R.string.style_studio_export to onExport,
                R.string.style_studio_import to onImport,
            ).forEach { (label, action) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        expanded = false
                        action()
                    },
                )
            }
        }
    }
}
