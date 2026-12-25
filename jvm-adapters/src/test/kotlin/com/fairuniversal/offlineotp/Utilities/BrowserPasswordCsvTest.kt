package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.BrowserCsvCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserPasswordCsvTest {
    private fun parse(text: String) = BrowserCsvCodec.parse(text.toByteArray(Charsets.UTF_8))
    private fun success(text: String) = parse(text) as BrowserCsvCodec.Result.Success
    private fun fails(text: String, error: BrowserCsvCodec.Error) {
        assertEquals(error, (parse(text) as BrowserCsvCodec.Result.Failure).error)
    }

    @Test fun chromeFieldsAndQuotedMultilineContentSurvive() {
        val result = success("\uFEFFname,url,username,password,note\r\n" +
            "Example,https://example.test,alice,\"p,\"\"q\"\"\",\"one\r\ntwo\"\r\n")
        assertEquals(BrowserCsvCodec.Browser.CHROME, result.browser)
        assertEquals("p,\"q\"", result.rows[0].valueAt(3))
        assertEquals("one\r\ntwo", result.rows[0].valueAt(4))
        assertTrue(!result.toString().contains("alice"))
        assertTrue(!result.rows[0].toString().contains("p,"))
    }

    @Test fun firefoxAndSafariPreserveEveryColumn() {
        val firefox = success("url,username,password,httpRealm,formActionOrigin,guid\n" +
            "https://example.test,bob,secret,realm,origin,id\n")
        assertEquals(BrowserCsvCodec.Browser.FIREFOX, firefox.browser)
        assertEquals("realm", firefox.rows[0].valueAt(3))
        val safari = success("Title,URL,Username,Password,Notes,OTPAuth\n" +
            "Site,https://example.test,user,secret,note,otpauth://example\n")
        assertEquals(BrowserCsvCodec.Browser.SAFARI, safari.browser)
        assertEquals("OTPAuth", safari.columns[5])
        assertEquals("otpauth://example", safari.rows[0].valueAt(5))
    }

    @Test fun rejectsMalformedOrAmbiguousInputWithoutLeakingIt() {
        fails("name,url,username,password\na,b,c,\"unterminated", BrowserCsvCodec.Error.INVALID_CSV)
        fails("name,url,username,password\na,b,c,\"bad\"x", BrowserCsvCodec.Error.INVALID_CSV)
        fails("name,url,username,password\na,b,c", BrowserCsvCodec.Error.INVALID_CSV)
        fails("name,url,username,password,PASSWORD\na,b,c,d,e", BrowserCsvCodec.Error.INVALID_CSV)
        fails("url,username,password\na,b,c", BrowserCsvCodec.Error.UNSUPPORTED_FORMAT)
        val invalidUtf8 = byteArrayOf(0xc3.toByte(), 0x28)
        assertEquals(BrowserCsvCodec.Error.INVALID_UTF8,
            (BrowserCsvCodec.parse(invalidUtf8) as BrowserCsvCodec.Result.Failure).error)
        fails("name,url,username,password\na,b,c," + "x".repeat(BrowserCsvCodec.MAX_FIELD_CHARS + 1),
            BrowserCsvCodec.Error.TOO_LARGE)
    }

    @Test fun boundedRowsAndInput() {
        val header = "name,url,username,password\n"
        val rows = "site,url,user,pass\n".repeat(BrowserCsvCodec.MAX_ROWS + 1)
        fails(header + rows, BrowserCsvCodec.Error.TOO_MANY_ROWS)
        assertEquals(BrowserCsvCodec.Error.TOO_LARGE,
            (BrowserCsvCodec.parse(ByteArray(BrowserCsvCodec.MAX_FILE_BYTES + 1)) as BrowserCsvCodec.Result.Failure).error)
    }
}
