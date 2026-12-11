/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.mods

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class ModAssetValidationTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun ascii(text: String, padTo: Int = 16) = text.toByteArray(Charsets.US_ASCII).copyOf(maxOf(padTo, text.length))

    @Test
    fun sniff_recognisesAllowedFormatsByContent() {
        assertEquals("png", ModAssetValidation.sniffExtension(bytes(0x89, 'P'.code, 'N'.code, 'G'.code, 0x0D, 0x0A)))
        assertEquals("jpg", ModAssetValidation.sniffExtension(bytes(0xFF, 0xD8, 0xFF, 0xE0)))
        assertEquals("gif", ModAssetValidation.sniffExtension(ascii("GIF89a")))
        assertEquals("gif", ModAssetValidation.sniffExtension(ascii("GIF87a")))
        val webp = ascii("RIFF").copyOf(16).also { "WEBP".forEachIndexed { i, c -> it[8 + i] = c.code.toByte() } }
        assertEquals("webp", ModAssetValidation.sniffExtension(webp))
        assertEquals("ttf", ModAssetValidation.sniffExtension(bytes(0x00, 0x01, 0x00, 0x00)))
        assertEquals("otf", ModAssetValidation.sniffExtension(ascii("OTTO")))
    }

    @Test
    fun sniff_rejectsEverythingElse_evenWithAnImageName() {
        assertNull(ModAssetValidation.sniffExtension(ascii("MZ\u0090\u0000"))) // Windows executable
        assertNull(ModAssetValidation.sniffExtension(ascii("PK\u0003\u0004"))) // zip
        assertNull(ModAssetValidation.sniffExtension(ascii("<svg ")))
        assertNull(ModAssetValidation.sniffExtension(ascii("ttcf"))) // font collections are not accepted
        assertNull(ModAssetValidation.sniffExtension(ByteArray(0)))
    }

    @Test
    fun isAllowed_matchesKind() {
        assertTrue(ModAssetValidation.isAllowed("gif", ModAssetKind.GIF))
        assertTrue(ModAssetValidation.isAllowed("jpg", ModAssetKind.IMAGE))
        assertFalse(ModAssetValidation.isAllowed("jpg", ModAssetKind.GIF))
        assertFalse(ModAssetValidation.isAllowed("ttf", ModAssetKind.IMAGE))
        assertTrue(ModAssetValidation.isAllowed("otf", ModAssetKind.FONT))
        assertFalse(ModAssetValidation.isAllowed("png", ModAssetKind.FONT))
        assertFalse(ModAssetValidation.isAllowed(null, ModAssetKind.IMAGE))
    }

    @Test
    fun readCapped_stopsAtTheLimit() {
        val data = ByteArray(100) { it.toByte() }
        assertNotNull(ModAssetValidation.readCapped(ByteArrayInputStream(data), 100))
        assertNull(ModAssetValidation.readCapped(ByteArrayInputStream(data), 99))
    }

    @Test
    fun dimensions_areBounded() {
        assertTrue(ModAssetValidation.dimensionsOk(1, 1))
        assertTrue(ModAssetValidation.dimensionsOk(4096, 4096))
        assertFalse(ModAssetValidation.dimensionsOk(4097, 10))
        assertFalse(ModAssetValidation.dimensionsOk(0, 10))
        assertFalse(ModAssetValidation.dimensionsOk(-1, -1)) // failed decode
    }
}
