/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods

import moe.rukamori.archivetune.mods.pack.ModManifest
import moe.rukamori.archivetune.mods.pack.ModPackCodec
import moe.rukamori.archivetune.mods.pack.ModStylePresets
import moe.rukamori.archivetune.mods.pack.ModStyleTransfer
import moe.rukamori.archivetune.ui.mods.BackgroundSpec
import moe.rukamori.archivetune.ui.mods.BackgroundType
import moe.rukamori.archivetune.ui.mods.FontSource
import moe.rukamori.archivetune.ui.mods.FontSpec
import moe.rukamori.archivetune.ui.mods.LyricsPresentation
import moe.rukamori.archivetune.ui.mods.LyricsStyleSpec
import moe.rukamori.archivetune.ui.mods.ModStyle
import moe.rukamori.archivetune.ui.mods.PlaybarStyleSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModPackCodecTest {
    private val gif = "GIF89a".toByteArray() + ByteArray(32)
    private val style =
        ModStyle(
            name = "Neon",
            lyrics = LyricsStyleSpec(presentation = LyricsPresentation.FOCUS, background = BackgroundSpec(BackgroundType.GIF, asset = "assets/bg.gif")),
            playbar = PlaybarStyleSpec(thumbGif = "assets/cat.gif"),
        )

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            for ((name, bytes) in entries) {
                z.putNextEntry(ZipEntry(name))
                z.write(bytes)
                z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private val manifest = """{"id":"neon","name":"Neon"}""".toByteArray()

    private fun assertRejected(
        bytes: ByteArray,
        expected: ModError,
    ) {
        try {
            ModPackCodec.read(ByteArrayInputStream(bytes))
            fail("Expected the pack to be rejected")
        } catch (exception: ModException) {
            assertEquals(expected, exception.error)
        }
    }

    @Test
    fun writeThenRead_roundTrips() {
        val out = ByteArrayOutputStream()
        ModPackCodec.write(out, ModManifest(id = "neon", name = "Neon"), style, mapOf("assets/bg.gif" to gif, "assets/cat.gif" to gif))
        val pack = ModPackCodec.read(ByteArrayInputStream(out.toByteArray()))
        assertEquals("neon", pack.manifest.id)
        assertEquals(style.sanitized(), pack.style)
        assertArrayEquals(gif, pack.assets["assets/bg.gif"])
        assertNull(pack.script)
    }

    @Test
    fun pathTraversal_isRejected() {
        assertRejected(zip("manifest.json" to manifest, "style.json" to style.toJson().toByteArray(), "../evil.gif" to gif), ModError.PACK_UNSAFE_PATH)
        assertRejected(zip("manifest.json" to manifest, "style.json" to style.toJson().toByteArray(), "assets/../../x.gif" to gif), ModError.PACK_UNSAFE_PATH)
        assertRejected(zip("manifest.json" to manifest, "style.json" to style.toJson().toByteArray(), "/abs.gif" to gif), ModError.PACK_UNSAFE_PATH)
    }

    @Test
    fun missingManifestOrStyle_isRejected() {
        assertRejected(zip("style.json" to style.toJson().toByteArray()), ModError.PACK_NO_MANIFEST)
        assertRejected(zip("manifest.json" to manifest), ModError.PACK_NO_STYLE)
        assertRejected(zip("manifest.json" to "{not json".toByteArray(), "style.json" to style.toJson().toByteArray()), ModError.PACK_BAD_MANIFEST)
    }

    @Test
    fun badPackId_isRejected() {
        assertRejected(zip("manifest.json" to """{"id":"../x","name":"x"}""".toByteArray(), "style.json" to style.toJson().toByteArray()), ModError.PACK_BAD_ID)
    }

    @Test
    fun zipBomb_stopsAtTheEntryLimit() {
        // Highly compressible: tiny on disk, larger than the per-entry cap once inflated.
        val huge = ByteArray((ModPackCodec.MAX_ENTRY_BYTES + 1).toInt())
        assertRejected(zip("manifest.json" to manifest, "style.json" to style.toJson().toByteArray(), "assets/bg.gif" to huge), ModError.FILE_TOO_LARGE)
    }

    @Test
    fun tooManyEntries_isRejected() {
        val entries = (0..ModPackCodec.MAX_ENTRIES).map { "assets/f$it.gif" to gif }.toTypedArray()
        assertRejected(zip("manifest.json" to manifest, "style.json" to style.toJson().toByteArray(), *entries), ModError.PACK_TOO_MANY_FILES)
    }

    @Test
    fun unknownFiles_areIgnored_andUnreferencedAssetsDropped() {
        val pack =
            ModPackCodec.read(
                ByteArrayInputStream(
                    zip(
                        "manifest.json" to manifest,
                        "style.json" to style.toJson().toByteArray(),
                        "README.md" to "hi".toByteArray(),
                        "__MACOSX/._x" to ByteArray(4),
                        "assets/bg.gif" to gif,
                        "assets/unused.gif" to gif,
                    ),
                ),
            )
        assertEquals(setOf("assets/bg.gif"), pack.assets.keys)
        // The thumb pointed at a file not in the pack, so the ref is dropped.
        assertNull(pack.style.playbar.thumbGif)
    }

    @Test
    fun scriptIsCarried_forLaterLevels() {
        val pack =
            ModPackCodec.read(
                ByteArrayInputStream(
                    zip("manifest.json" to manifest, "style.json" to style.toJson().toByteArray(), "script.js" to "yuma.on('beat', function(){})".toByteArray()),
                ),
            )
        assertTrue(pack.script!!.contains("beat"))
    }

    @Test
    fun idFromName_isSafe() {
        assertEquals("neon-night", ModPackCodec.idFromName("Neon Night!"))
        assertEquals("style", ModPackCodec.idFromName("✨✨"))
        assertTrue(ModManifest(id = ModPackCodec.idFromName("Ünïcode Ñame 2"), name = "x").isIdValid)
    }

    @Test
    fun assetKinds_followUsage() {
        val kinds =
            ModStyleTransfer.assetKinds(
                ModStyle(
                    lyrics = LyricsStyleSpec(font = FontSpec(FontSource.ASSET, "assets/f.ttf"), background = BackgroundSpec(BackgroundType.IMAGE, asset = "assets/b.png")),
                    playbar = PlaybarStyleSpec(thumbGif = "assets/t.gif"),
                ),
            )
        assertEquals(ModAssetKind.FONT, kinds["assets/f.ttf"])
        assertEquals(ModAssetKind.IMAGE, kinds["assets/b.png"])
        assertEquals(ModAssetKind.GIF, kinds["assets/t.gif"])
    }

    @Test
    fun presets_upsertByName_andSurviveGarbage() {
        val a = ModStyle(name = "A")
        val list = ModStylePresets.upsert(ModStylePresets.upsert(emptyList(), a), a.copy(lyrics = LyricsStyleSpec(sizeScale = 1.2f)))
        assertEquals(1, list.size)
        assertEquals(1.2f, list.first().lyrics.sizeScale)
        assertEquals(list, ModStylePresets.decode(ModStylePresets.encode(list)))
        assertEquals(emptyList<ModStyle>(), ModStylePresets.decode("{garbage"))
    }
}
