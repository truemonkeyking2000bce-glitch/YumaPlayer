/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.mods

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.mods.pack.ModPackCodec
import moe.rukamori.archivetune.ui.component.YumaAlertDialog
import moe.rukamori.archivetune.ui.screens.settings.components.YumaSettingsScaffold
import moe.rukamori.archivetune.ui.screens.settings.customize.CustomizeRoutes
import moe.rukamori.archivetune.ui.utils.backToMain

private val PackMimeTypes = arrayOf("application/zip", "application/octet-stream", "*/*")

/** Coordinator: collects state and one-off messages, owns the system file pickers, forwards intents. */
@Composable
fun ModsScreen(
    navController: NavController,
    viewModel: ModsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onIntent = remember(viewModel) { viewModel::onIntent }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var pendingExportId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.uiEffects.collect { effect ->
            when (effect) {
                is ModsUiEffect.Message -> {
                    val text = effect.argument?.let { context.getString(effect.messageRes, it) } ?: context.getString(effect.messageRes)
                    snackbarHostState.showSnackbar(text)
                }
            }
        }
    }

    val installPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) onIntent(ModsUiIntent.Install(uri))
        }
    val exportPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
            val packId = pendingExportId
            pendingExportId = null
            if (uri != null && packId != null) onIntent(ModsUiIntent.Export(packId, uri))
        }

    ModsScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onIntent = onIntent,
        onInstallClick = { installPicker.launch(PackMimeTypes) },
        onExportClick = { packId ->
            pendingExportId = packId
            exportPicker.launch("$packId.${ModPackCodec.EXTENSION}")
        },
        onOpenStudio = { navController.navigate(CustomizeRoutes.STYLE_STUDIO) },
        onBackClick = navController::navigateUp,
        onBackLongClick = navController::backToMain,
    )
}

@Composable
internal fun ModsScreenContent(
    state: ModsUiState,
    snackbarHostState: SnackbarHostState,
    onIntent: (ModsUiIntent) -> Unit,
    onInstallClick: () -> Unit,
    onExportClick: (packId: String) -> Unit,
    onOpenStudio: () -> Unit,
    onBackClick: () -> Unit,
    onBackLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<ModPackUiModel?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        YumaSettingsScaffold(
            title = { Text(stringResource(R.string.mods_title)) },
            onBackClick = onBackClick,
            onBackLongClick = onBackLongClick,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) {
            ModsActionsSection(
                isBusy = state.isBusy,
                onInstallClick = onInstallClick,
                onOpenStudio = onOpenStudio,
            )
            ModsActiveSection(
                isOff = state.isOff,
                customStyleName = state.customStyleName,
                onTurnOff = { onIntent(ModsUiIntent.TurnOff) },
            )
            ModsInstalledSection(
                list = state.list,
                onActivate = { onIntent(ModsUiIntent.Activate(it.id)) },
                onExport = { onExportClick(it.id) },
                onDelete = { pendingDelete = it },
                onRetry = { onIntent(ModsUiIntent.Retry) },
            )
        }

        pendingDelete?.let { pack ->
            YumaAlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text(stringResource(R.string.mods_delete_title, pack.name)) },
                text = { Text(stringResource(R.string.mods_delete_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingDelete = null
                            onIntent(ModsUiIntent.Delete(pack.id))
                        },
                    ) { Text(stringResource(R.string.delete)) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
    }
}
