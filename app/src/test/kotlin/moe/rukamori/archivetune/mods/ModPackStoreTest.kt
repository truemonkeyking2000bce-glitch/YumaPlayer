/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods

import moe.rukamori.archivetune.mods.pack.ModManifest
import moe.rukamori.archivetune.mods.pack.ModPackCodec
import moe.rukamori.archivetune.mods.pack.ModPackStore
import moe.rukamori.archivetune.ui.mods.BackgroundSpec
import moe.rukamori.archivetune.ui.mods.BackgroundType
import moe.rukamori.archivetune.ui.mods.LyricsPresentation
import moe.rukamori.archivetune.ui.mods.LyricsStyleSpec
import moe.rukamori.archivetune.ui.mods.ModAssetRef
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.mods.PlaybarStyleSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class ModPackStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val gif = "GIF89a".toByteArray() + ByteArray(32)
    private val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte()) + ByteArray(32)

    private fun store(bounds: (ByteArray) -> Pair<Int, Int>? = { 64 to 64 }): ModPackStore =
        ModPackStore(packsDir = File(temp.root, "mods/packs"), refPrefix = "packs", imageBounds = bounds)

    private fun style(sizeScale: Float = 1f) =
        ModStyle(
            lyrics =
                LyricsStyleSpec(
                    presentation = LyricsPresentation.FOCUS,
                    sizeScale = sizeScale,
                    background = BackgroundSpec(BackgroundType.GIF, asset = "assets/bg.gif"),
                ),
            playbar = PlaybarStyleSpec(thumbGif = "assets/cat.gif"),
        )

    private fun pack(
        id: String = "neon",
        name: String = "Neon",
        style: ModStyle = style(),
        assets: Map<String, ByteArray> = mapOf("assets/bg.gif" to gif, "assets/cat.gif" to gif),
        script: String? = null,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ModPackCodec.write(out, ModManifest(id = id, name = name, author = "me", version = "2.1"), style, assets, script)
        return out.toByteArray()
    }

    private fun install(store: ModPackStore, bytes: ByteArray) = store.install(ByteArrayInputStream(bytes))

    @Test
    fun install_storesPack_andRewritesRefsIntoItsFolder() {
        val store = store()
        val installed = install(store, pack())
        assertEquals("neon", installed.id)
        assertEquals("Neon", installed.style.name)
        val refs = installed.style.assetRefs()
        assertEquals(2, refs.size)
        refs.forEach { ref ->
            assertTrue(ref, ref.startsWith("packs/neon/assets/"))
            assertTrue(ref, ModAssetRef.isValid(ref))
            assertTrue(File(temp.root, "mods/$ref").isFile)
        }
        assertEquals(listOf("neon"), store.list().map { it.id })
        assertFalse(installed.hasScript)
    }

    @Test
    fun install_sameId_updatesInPlace() {
        val store = store()
        install(store, pack(style = style(sizeScale = 1f)))
        val updated = install(store, pack(style = style(sizeScale = 1.4f)))
        assertEquals(1.4f, updated.style.lyrics.sizeScale)
        assertEquals(1, store.list().size)
    }

    @Test
    fun failedInstall_keepsTheExistingVersion_andLeavesNoTempFolders() {
        val store = store()
        install(store, pack())
        // One asset is not an image at all, so content validation fails before anything is replaced.
        val bad = pack(assets = mapOf("assets/bg.gif" to "not an image".toByteArray(), "assets/cat.gif" to gif))
        try {
            install(store, bad)
            fail("Expected the install to fail")
        } catch (exception: ModException) {
            assertEquals(ModError.UNSUPPORTED_FILE_TYPE, exception.error)
        }
        assertNotNull(store.get("neon"))
        assertEquals(2, store.get("neon")!!.style.assetRefs().size)
        val leftovers = File(temp.root, "mods/packs").listFiles()!!.map { it.name }
        assertEquals(listOf("neon"), leftovers)
    }

    @Test
    fun oversizedImageDimensions_areRejected() {
        val store = store(bounds = { 9000 to 9000 })
        try {
            install(store, pack())
            fail("Expected the install to fail")
        } catch (exception: ModException) {
            assertEquals(ModError.IMAGE_INVALID, exception.error)
        }
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun assetsAreStoredUnderGeneratedNames_withTheirRealExtension() {
        val store = store()
        // A PNG shipped with a .gif name is stored as .png.
        val installed = install(store, pack(assets = mapOf("assets/bg.gif" to png, "assets/cat.gif" to gif)))
        val names = File(temp.root, "mods/packs/neon/assets").list()!!.sorted()
        assertEquals(listOf("a0.png", "a1.gif"), names)
        assertTrue(installed.style.lyrics.background.asset!!.endsWith("a0.png"))
    }

    @Test
    fun script_isStoredButOnlyExposedAsText() {
        val store = store()
        val installed = install(store, pack(script = "yuma.on('beat', function () {})"))
        assertTrue(installed.hasScript)
        assertTrue(store.script("neon")!!.contains("beat"))
        assertNull(store.script("missing"))
    }

    @Test
    fun export_roundTripsThroughInstall() {
        val store = store()
        install(store, pack(script = "// hi"))
        val out = ByteArrayOutputStream()
        store.export("neon", out)

        val exported = ModPackCodec.read(ByteArrayInputStream(out.toByteArray()))
        assertEquals("neon", exported.manifest.id)
        assertEquals("2.1", exported.manifest.version)
        assertEquals(2, exported.assets.size)
        assertArrayEquals(gif, exported.assets.values.first())
        assertEquals("// hi", exported.script)

        val other = ModPackStore(File(temp.root, "other/packs"), "packs") { 64 to 64 }
        val reinstalled = other.install(ByteArrayInputStream(out.toByteArray()))
        assertEquals(LyricsPresentation.FOCUS, reinstalled.style.lyrics.presentation)
        assertEquals(2, reinstalled.style.assetRefs().size)
    }

    @Test
    fun delete_removesThePack() {
        val store = store()
        install(store, pack())
        assertTrue(store.delete("neon"))
        assertTrue(store.list().isEmpty())
        assertFalse(store.delete("neon"))
    }

    @Test
    fun unsafeIds_neverTouchTheFilesystem() {
        val store = store()
        assertNull(store.get("../x"))
        assertFalse(store.delete("../../etc"))
        assertFalse(store.delete("a..b"))
        try {
            store.export("../x", ByteArrayOutputStream())
            fail("Expected export to fail")
        } catch (exception: ModException) {
            assertEquals(ModError.PACK_NOT_INSTALLED, exception.error)
        }
    }

    @Test
    fun list_skipsBrokenFolders_andCleansStaleTempFolders() {
        val store = store()
        install(store, pack())
        val packs = File(temp.root, "mods/packs")
        File(packs, "broken").mkdirs()
        File(packs, "mismatch").mkdirs()
        File(packs, "mismatch/manifest.json").writeText("""{"id":"other","name":"x"}""")
        File(packs, "mismatch/style.json").writeText("{}")
        File(packs, ".installing-old-1234").mkdirs()

        assertEquals(listOf("neon"), store.list().map { it.id })
        assertFalse(File(packs, ".installing-old-1234").exists())
    }

    @Test
    fun packLimit_blocksNewPacks_butAllowsUpdates() {
        val store = store()
        repeat(ModPackStore.MAX_PACKS) { install(store, pack(id = "p$it", name = "P$it")) }
        try {
            install(store, pack(id = "one-too-many"))
            fail("Expected the install to fail")
        } catch (exception: ModException) {
            assertEquals(ModError.TOO_MANY_PACKS, exception.error)
        }
        install(store, pack(id = "p0", name = "P0 updated"))
        assertEquals("P0 updated", store.get("p0")!!.manifest.name)
    }
}
