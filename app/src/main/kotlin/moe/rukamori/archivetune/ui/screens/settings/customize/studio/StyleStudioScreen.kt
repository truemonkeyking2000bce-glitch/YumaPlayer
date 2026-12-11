/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.settings.customize.studio

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.LocalAnimationIntensity
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.ActiveModPackIdKey
import moe.rukamori.archivetune.constants.ActiveModStyleKey
import moe.rukamori.archivetune.constants.ModStylePresetsKey
import moe.rukamori.archivetune.mods.LocalActiveModStyle
import moe.rukamori.archivetune.mods.ModAssetImporter
import moe.rukamori.archivetune.mods.ModAssetKind
import moe.rukamori.archivetune.mods.ModBackground
import moe.rukamori.archivetune.mods.ModFiles
import moe.rukamori.archivetune.mods.ModImage
import moe.rukamori.archivetune.mods.pack.ModPackCodec
import moe.rukamori.archivetune.mods.pack.ModStylePresets
import moe.rukamori.archivetune.mods.pack.ModStyleTransfer
import moe.rukamori.archivetune.mods.rememberActiveModStyle
import moe.rukamori.archivetune.mods.rememberModFontFamily
import moe.rukamori.archivetune.ui.component.lyrics.YumaKaraokeView
import moe.rukamori.archivetune.ui.component.lyrics.YumaLyricsStyle
import moe.rukamori.archivetune.ui.mods.BackgroundType
import moe.rukamori.archivetune.ui.mods.FontSource
import moe.rukamori.archivetune.ui.mods.FontSpec
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.mods.applyTo
import moe.rukamori.archivetune.ui.player.player_0.PlayerProgressSlider
import moe.rukamori.archivetune.ui.screens.settings.components.YumaSettingsScaffold
import moe.rukamori.archivetune.ui.screens.settings.customize.mods.modErrorMessageRes
import moe.rukamori.archivetune.ui.screens.settings.components.playerAwareBottomInset
import moe.rukamori.archivetune.ui.theme.rememberArchiveTuneLyricsFontFamily
import moe.rukamori.archivetune.ui.utils.backToMain
import moe.rukamori.archivetune.utils.PreferenceStore
import moe.rukamori.archivetune.utils.dataStore
import moe.rukamori.archivetune.utils.rememberPreference

/** Which slot a picked file goes into. */
internal enum class StudioAssetTarget(val kind: ModAssetKind) {
    FONT(ModAssetKind.FONT),
    LYRICS_IMAGE(ModAssetKind.IMAGE),
    LYRICS_GIF(ModAssetKind.GIF),
    PLAYBAR_IMAGE(ModAssetKind.IMAGE),
    PLAYBAR_GIF(ModAssetKind.GIF),
    THUMB(ModAssetKind.GIF),
    DECORATION(ModAssetKind.GIF),
}

internal enum class StudioTab(val labelRes: Int) {
    PRESETS(R.string.style_tab_presets),
    LYRICS(R.string.style_tab_lyrics),
    COLORS(R.string.style_tab_colors),
    MOTION(R.string.style_tab_motion),
    BACKGROUND(R.string.style_tab_background),
    PLAYBAR(R.string.style_tab_playbar),
}

private val DraftSaver =
    Saver<ModStyle, String>(
        save = { it.toJson() },
        restore = { ModStyle.fromJsonOrNull(it) ?: ModStyle.Default },
    )

/**
 * The lyrics & playbar style editor: a live preview on top, tabbed controls below. Changes stay in a draft
 * until Apply; presets are saved to preferences and can be exported or imported as `.yumamod` files.
 */
@Composable
fun StyleStudioScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val active = rememberActiveModStyle()
    val (presetsJson) = rememberPreference(ModStylePresetsKey, "")
    val presets = remember(presetsJson) { ModStylePresets.decode(presetsJson) }

    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(active ?: ModStyle.Default) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showMenu by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var pendingTarget by rememberSaveable { mutableStateOf<StudioAssetTarget?>(null) }

    val messages = StudioMessages.rememberAll()

    fun toast(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }

    fun savePresets(list: List<ModStyle>) {
        PreferenceStore.launchEdit(context.dataStore) { this[ModStylePresetsKey] = ModStylePresets.encode(list) }
    }

    val assetPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val target = pendingTarget
            pendingTarget = null
            if (uri == null || target == null) return@rememberLauncherForActivityResult
            scope.launch {
                ModAssetImporter
                    .import(context, uri, target.kind)
                    .onSuccess { ref -> draft = draft.withAsset(target, ref) }
                    .onFailure { toast(context.getString(it.modErrorMessageRes())) }
            }
        }

    val exporter =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                ModStyleTransfer
                    .export(context, draft, uri)
                    .onSuccess { toast(messages.exported) }
                    .onFailure { toast(context.getString(it.modErrorMessageRes())) }
            }
        }

    val importer =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                ModStyleTransfer
                    .import(context, uri)
                    .onSuccess { imported ->
                        draft = imported.style
                        savePresets(ModStylePresets.upsert(presets, imported.style))
                        toast(if (imported.hadScript) messages.importedScriptLater(imported.style.name) else messages.imported(imported.style.name))
                    }.onFailure { toast(context.getString(it.modErrorMessageRes())) }
            }
        }

    YumaSettingsScaffold(
        title = { Text(stringResource(R.string.style_studio_title)) },
        onBackClick = navController::navigateUp,
        onBackLongClick = navController::backToMain,
        scrollable = false,
        snackbarHost = { SnackbarHost(snackbar) },
        actions = {
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(painterResource(R.drawable.more_vert), contentDescription = stringResource(R.string.style_studio_more))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.style_studio_save_preset)) },
                        onClick = {
                            showMenu = false
                            showSaveDialog = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.style_studio_export)) },
                        onClick = {
                            showMenu = false
                            exporter.launch("${ModPackCodec.idFromName(draft.name.ifBlank { "my-style" })}.${ModPackCodec.EXTENSION}")
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.style_studio_import)) },
                        onClick = {
                            showMenu = false
                            importer.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                        },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding()),
        ) {
            StylePreview(
                draft = draft,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = active?.let { stringResource(R.string.style_studio_active_badge, it.name.ifBlank { "Custom" }) }
                        ?: stringResource(R.string.style_studio_off_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        PreferenceStore.launchEdit(context.dataStore) {
                            this[ActiveModStyleKey] = ""
                            this[ActiveModPackIdKey] = ""
                        }
                        toast(messages.turnedOff)
                    },
                    enabled = active != null,
                ) { Text(stringResource(R.string.style_studio_turn_off)) }
                Button(
                    onClick = {
                        val clean = draft.sanitized()
                        // A studio style is not an installed pack, so the active-pack id is cleared with it.
                        PreferenceStore.launchEdit(context.dataStore) {
                            this[ActiveModStyleKey] = clean.toJson()
                            this[ActiveModPackIdKey] = ""
                        }
                        scope.launch { cleanUnusedAssets(context, listOf(clean) + presets + draft) }
                        toast(messages.applied)
                    },
                ) { Text(stringResource(R.string.style_studio_apply)) }
            }

            PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                StudioTab.entries.forEachIndexed { index, studioTab ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(stringResource(studioTab.labelRes)) },
                    )
                }
            }

            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = playerAwareBottomInset() + 24.dp),
            ) {
                val pick: (StudioAssetTarget) -> Unit = { target ->
                    pendingTarget = target
                    assetPicker.launch(target.kind.mimeTypes)
                }
                when (StudioTab.entries[tab]) {
                    StudioTab.PRESETS ->
                        PresetsTab(
                            draft = draft,
                            presets = presets,
                            onPick = { draft = it },
                            onDelete = { victim -> savePresets(presets.filterNot { it.name == victim.name }) },
                        )
                    StudioTab.LYRICS -> LyricsTab(draft.lyrics, onChange = { draft = draft.copy(lyrics = it) }, onPickFont = { pick(StudioAssetTarget.FONT) })
                    StudioTab.COLORS -> ColorsTab(draft.lyrics, onChange = { draft = draft.copy(lyrics = it) })
                    StudioTab.MOTION -> MotionTab(draft.lyrics, LocalAnimationIntensity.current, onChange = { draft = draft.copy(lyrics = it) })
                    StudioTab.BACKGROUND ->
                        BackgroundEditor(
                            title = stringResource(R.string.style_background_lyrics),
                            spec = draft.lyrics.background,
                            onChange = { draft = draft.copy(lyrics = draft.lyrics.copy(background = it)) },
                            onPickImage = { pick(StudioAssetTarget.LYRICS_IMAGE) },
                            onPickGif = { pick(StudioAssetTarget.LYRICS_GIF) },
                        )
                    StudioTab.PLAYBAR -> PlaybarTab(draft.playbar, onChange = { draft = draft.copy(playbar = it) }, onPick = pick)
                }
            }
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf(draft.name.ifBlank { "My style" }) }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.style_studio_save_preset)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(ModStyle.MAX_NAME_LENGTH) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.style_studio_preset_name)) },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        draft = draft.copy(name = name.trim())
                        savePresets(ModStylePresets.upsert(presets, draft))
                        showSaveDialog = false
                        toast(messages.saved(name.trim()))
                    },
                ) { Text(stringResource(R.string.style_studio_save)) }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text(stringResource(R.string.style_studio_cancel)) } },
        )
    }
}

/** Puts an imported asset into the slot it was picked for, switching that slot's type if needed. */
internal fun ModStyle.withAsset(
    target: StudioAssetTarget,
    ref: String,
): ModStyle =
    when (target) {
        StudioAssetTarget.FONT ->
            copy(lyrics = lyrics.copy(font = FontSpec(FontSource.ASSET, ref)))
        StudioAssetTarget.LYRICS_IMAGE ->
            copy(lyrics = lyrics.copy(background = lyrics.background.copy(type = BackgroundType.IMAGE, asset = ref, colors = emptyList())))
        StudioAssetTarget.LYRICS_GIF ->
            copy(lyrics = lyrics.copy(background = lyrics.background.copy(type = BackgroundType.GIF, asset = ref, colors = emptyList())))
        StudioAssetTarget.PLAYBAR_IMAGE ->
            copy(playbar = playbar.copy(background = playbar.background.copy(type = BackgroundType.IMAGE, asset = ref, colors = emptyList())))
        StudioAssetTarget.PLAYBAR_GIF ->
            copy(playbar = playbar.copy(background = playbar.background.copy(type = BackgroundType.GIF, asset = ref, colors = emptyList())))
        StudioAssetTarget.THUMB -> copy(playbar = playbar.copy(thumbGif = ref))
        StudioAssetTarget.DECORATION -> copy(playbar = playbar.copy(decorationGif = ref))
    }.sanitized()

/** Deletes imported files that no saved, active or in-progress style still uses. */
private suspend fun cleanUnusedAssets(
    context: Context,
    keep: List<ModStyle>,
) {
    withContext(Dispatchers.IO) {
        val used = keep.flatMap { it.assetRefs() }.mapNotNull { ModFiles.resolve(context, it)?.canonicalPath }.toSet()
        ModFiles.customDir(context).listFiles()?.forEach { file ->
            if (file.isFile && file.canonicalPath !in used) file.delete()
        }
    }
}

/**
 * Live preview: the real lyrics engine on a looping demo song, plus a mini playbar and progress slider,
 * all rendered from the draft. The clock only runs while this screen is composed.
 */
@Composable
private fun StylePreview(
    draft: ModStyle,
    modifier: Modifier = Modifier,
) {
    val intensity = LocalAnimationIntensity.current
    val baseFont = rememberArchiveTuneLyricsFontFamily()
    val modFont = rememberModFontFamily(draft.lyrics.font)
    val lyricsStyle =
        remember(draft, intensity, baseFont, modFont) {
            draft.lyrics.applyTo(
                YumaLyricsStyle(textColor = Color.White, fontFamily = baseFont, textScale = 0.78f),
                intensity,
                modFont,
            )
        }
    var positionMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) {
            withFrameMillis { now -> positionMs = (now - start) % DemoLyrics.LOOP_MS }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF14161C)),
        ) {
            ModBackground(spec = draft.lyrics.background, modifier = Modifier.fillMaxSize())
            YumaKaraokeView(
                document = DemoLyrics.document,
                positionMsProvider = { positionMs },
                style = lyricsStyle,
                autoScrollEnabled = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(10.dp))
        // The slider and mini bar read the style from the composition local, so the preview overrides it.
        CompositionLocalProvider(LocalActiveModStyle provides draft) {
            PreviewPlaybar(draft = draft, progress = { (positionMs.toFloat() / DemoLyrics.LOOP_MS).coerceIn(0f, 1f) })
        }
    }
}

@Composable
private fun PreviewPlaybar(
    draft: ModStyle,
    progress: () -> Float,
) {
    Column {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            ModBackground(spec = draft.playbar.background, modifier = Modifier.fillMaxSize())
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            ) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF2E3442)))
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(stringResource(R.string.style_studio_preview_song), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.style_studio_preview_artist), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                }
                draft.playbar.decorationGif?.let { ModImage(ref = it, contentScale = ContentScale.Fit, modifier = Modifier.size(30.dp)) }
                Spacer(Modifier.width(8.dp))
                Icon(painterResource(R.drawable.play), contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        PlayerProgressSlider(
            // Constant value: the fill is drawn from progressFractionProvider, so the preview clock never
            // recomposes this subtree.
            value = 0f,
            valueRange = 0f..1f,
            onValueChange = {},
            onValueChangeStarted = {},
            onValueChangeFinished = {},
            accentColor = MaterialTheme.colorScheme.primary,
            progressFractionProvider = progress,
            trackKey = "style_studio_preview",
            markerMs = null,
            durationMs = DemoLyrics.LOOP_MS,
            maxRange = DemoLyrics.LOOP_MS.toFloat(),
            enabled = false,
        )
    }
}

/** Snackbar texts resolved once per composition so callbacks can use them. */
private class StudioMessages(
    val applied: String,
    val turnedOff: String,
    val exported: String,
    private val savedFormat: String,
    private val importedFormat: String,
    private val importedScriptFormat: String,
) {
    fun saved(name: String) = savedFormat.format(name)

    fun imported(name: String) = importedFormat.format(name)

    fun importedScriptLater(name: String) = importedScriptFormat.format(name)

    companion object {
        @Composable
        fun rememberAll(): StudioMessages {
            val applied = stringResource(R.string.style_studio_applied)
            val turnedOff = stringResource(R.string.style_studio_turned_off)
            val exported = stringResource(R.string.style_studio_exported)
            val saved = stringResource(R.string.style_studio_saved)
            val imported = stringResource(R.string.style_studio_imported)
            val importedScript = stringResource(R.string.style_studio_imported_script_later)
            return remember(applied, turnedOff, exported, saved, imported, importedScript) {
                StudioMessages(
                    applied,
                    turnedOff,
                    exported,
                    saved,
                    imported,
                    importedScript,
                )
            }
        }
    }
}
