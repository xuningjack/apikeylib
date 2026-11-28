package cn.jack.apikeynativelib

import org.junit.Assert.assertEquals
import org.junit.Test

class EncryptUtilTest {

    @Test
    fun md5ProducesStandardLowercaseHex() {
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", EncryptUtil.md5(""))
        assertEquals("81dc9bdb52d04dc20036dbd8313ed055", EncryptUtil.md5("1234"))
    }

    @Test
    fun expectedAuthorizationSortsByKeyAndHashesTwice() {
        val sortedExpected = EncryptUtil.md5(EncryptUtil.md5("1234") + MainActivity.APP_KEY)
        assertEquals(
            sortedExpected,
            EncryptUtil.expectedAuthorization("d=4&b=2&a=1&c=3", null, 0L, MainActivity.APP_KEY),
        )
    }

    @Test
    fun expectedAuthorizationSupports64BitTimestampAndToken() {
        val ts = 1764342485000L
        val expected = EncryptUtil.md5(EncryptUtil.md5("1234") + "tok" + MainActivity.APP_KEY + ts)
        assertEquals(
            expected,
            EncryptUtil.expectedAuthorization("a=1&b=2&c=3&d=4", "tok", ts, MainActivity.APP_KEY),
        )
    }

    @Test
    fun expectedAuthorizationHandlesNullAndEmpty() {
        val expected = EncryptUtil.md5(EncryptUtil.md5("") + MainActivity.APP_KEY)
        assertEquals(
            expected,
            EncryptUtil.expectedAuthorization(null, null, 0L, MainActivity.APP_KEY),
        )
        assertEquals(
            expected,
            EncryptUtil.expectedAuthorization("", null, 0L, MainActivity.APP_KEY),
        )
    }

    @Test
    fun urlEncodeMatchesNativeSpec() {
        assertEquals("hello+world%21", EncryptUtil.urlEncode("hello world!"))
        assertEquals("a-b_c.d~123", EncryptUtil.urlEncode("a-b_c.d~123"))
    }
}
