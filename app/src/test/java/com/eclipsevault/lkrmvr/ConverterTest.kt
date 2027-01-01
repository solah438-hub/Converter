package com.eclipsevault.lkrmvr

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ConverterTest {
    private val day = LocalDate.parse("2027-01-01")
    private val primary = """{"date":"2027-01-01","base":"LKR","quote":"MVR","rate":0.046182}"""
    private val fx = parseQuote(primary, false, day).rate

    @Test fun directionAndRounding() {
        assertEquals("46.18", convert("1000", fx, 2))
        assertEquals("0.05", convert("1", fx, 2))
        assertEquals("1.01", convert("1.005", java.math.BigDecimal.ONE, 2))
        assertEquals("46,182,000,000,000.0000", convert("999999999999999.99", fx, 4).let {
            assertEquals("46,181,999,999,999.9995", it)
            convert("1000000000000000", fx, 4)
        })
    }

    @Test fun editing() {
        listOf("", ".", "0.", "1", "1234", "123", "25.75", "999999999999999.99").forEach {
            assertTrue(validAmount.matches(it))
            assertEquals(it, grouped(it).replace(",", ""))
        }
        assertEquals("1,234,567.89", grouped("1234567.89"))
        listOf("1.2.3", "-1", "3.141", "2e3").forEach { assertFalse(validAmount.matches(it)) }
    }

    @Test fun fallback() {
        val response = """{"result":"success","base_code":"LKR","time_last_update_unix":1798761600,"rates":{"MVR":0.046278}}"""
        assertEquals("46.28", convert("1000", parseQuote(response, true, day).rate, 2))
    }

    @Test fun invalidResponses() {
        listOf("", "{}", primary.replace("MVR","USD"), primary.replace("LKR","USD"),
            primary.replace("0.046182","0"), primary.replace("2027","2026"), primary.replace("2027","2028")
        ).forEach { assertTrue(runCatching { parseQuote(it, false, day) }.isFailure) }
    }

    @Test fun releases() {
        val body = """{"tag_name":"v1.10.0","prerelease":false,"draft":false,"assets":[{"name":"Converter.apk","size":200,"browser_download_url":"https://github.com/solah438-hub/Converter/releases/download/v1.10.0/Converter.apk"}]}"""
        assertEquals("v1.10.0", latest(body, "1.9.9")?.tag)
        assertNull(latest(body, "1.10.0"))
        assertNull(latest(body, "2.0.0"))
        assertTrue(runCatching { latest(body.replace("github.com","example.org"), "1.0.0") }.isFailure)
        assertTrue(runCatching { latest(body.replace("false","true"), "1.0.0") }.isFailure)
    }
}
