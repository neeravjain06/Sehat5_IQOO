package com.team1032.sehat5

import com.team1032.sehat5.link.LinkCode
import com.team1032.sehat5.link.LinkError
import com.team1032.sehat5.link.LinkFile
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkFileTest {
    private val key = LinkCode.newKey()
    @Test fun codeRoundTrips() { assertArrayEquals(key, LinkCode.parse(LinkCode.format(key))) }
    @Test fun codeIs26CharsGrouped() { assertEquals(26, LinkCode.format(key).replace("-", "").length) }
    @Test fun parseToleratesPasteNoise() {
        val messy = "  " + LinkCode.format(key).lowercase().replace("-", " ") + "\n"
        assertArrayEquals(key, LinkCode.parse(messy))
    }
    @Test fun parseMapsLookalikes() { val c = LinkCode.format(key).replace('1', 'L').replace('0', 'O'); assertArrayEquals(key, LinkCode.parse(c)) }
    @Test fun parseRejectsShort() { assertNull(LinkCode.parse("ABCD-EFGH")) }
    @Test fun sealOpenRoundTrip() { val f = LinkFile.seal(key, "नमस्ते".toByteArray()); assertEquals("नमस्ते", String(LinkFile.open(key, f))) }
    @Test fun peekGivesLinkId() { assertEquals(LinkFile.linkId(key), LinkFile.peekLinkId(LinkFile.seal(key, byteArrayOf(1)))) }
    @Test(expected = LinkError.WrongCode::class) fun wrongKeyFails() { LinkFile.open(LinkCode.newKey(), LinkFile.seal(key, byteArrayOf(1))) }
    @Test(expected = LinkError.WrongCode::class) fun tamperFails() {
        val f = LinkFile.seal(key, ByteArray(64)); f[f.size - 1] = (f.last() + 1).toByte(); LinkFile.open(key, f)
    }
    @Test(expected = LinkError.NotAnUpdate::class) fun notAnUpdate() { LinkFile.open(key, "%PDF-1.7 hello world padding padding padding".toByteArray()) }
    @Test fun peekNullOnJunk() { assertNull(LinkFile.peekLinkId(byteArrayOf(1, 2, 3))) }
    @Test(expected = LinkError.NotAnUpdate::class) fun longFileWithWrongMagic() {
        val f = LinkFile.seal(key, ByteArray(64)); f[0] = 'X'.code.toByte(); LinkFile.open(key, f)
    }
    @Test(expected = LinkError.WrongCode::class) fun headerIvTamperFails() {
        // The 32-byte header (magic, link id, iv) is the AAD: changing the iv must not decrypt.
        val f = LinkFile.seal(key, ByteArray(64)); f[25] = (f[25] + 1).toByte(); LinkFile.open(key, f)
    }
}
