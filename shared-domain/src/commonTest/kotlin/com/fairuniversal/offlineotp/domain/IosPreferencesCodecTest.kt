package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class IosPreferencesCodecTest {
    private val codec = IosPreferencesCodec()
    private fun wire(settings: String, platform: String = "ios", version: String = "1", suffix: String = "") =
        """{"format":"offlineotp.preferences","version":$version,"platform":"$platform","settings":$settings$suffix}"""
    @Test fun allPortableKeysAndTypesRoundTripWhileDeviceSecretsAreNeverNamed() {
        // Pinned exactly like the 23 -> 24 bump: the catalog gains a key only by an explicit,
        // reviewed edit. It lost one too: `ui_sort_mode` went with the sort menu, because the list
        // order lives in the vault now and there is nothing portable about it.
        assertEquals(21, codec.catalog.size)
        assertEquals("BOOLEAN", codec.kind("ui_theme_black_auto"))
        val values = codec.catalog.map { rule -> when (rule.kind) {
            "BOOLEAN" -> PreferenceItem(rule.key, rule.kind, booleanValue = true)
            "INTEGER" -> PreferenceItem(rule.key, rule.kind, integerValue = Int.MIN_VALUE)
            "STRING" -> PreferenceItem(rule.key, rule.kind, text = "quote\"\n😀")
            "STRING_SET" -> PreferenceItem(rule.key, rule.kind, items = listOf("one", "two", "one"))
            else -> error("Unexpected catalog kind")
        } }
        val result = codec.export(values, values.map { it.key } + codec.deviceBound + listOf("z_future", "a_future"))
        assertNull(result.error); assertFalse(result.includesSecrets)
        assertEquals(listOf("a_future", "z_future"), result.unknown)
        val json = result.json!!
        codec.deviceBound.forEach { assertFalse(json.contains(it)) }
        val planned = codec.plan(json)
        assertNull(planned.error); assertEquals(21, planned.values.size)
        for (item in values) {
            val actual = planned.values.single { it.key == item.key }
            assertEquals(item.kind, actual.kind); assertEquals(item.booleanValue, actual.booleanValue)
            assertEquals(item.integerValue, actual.integerValue); assertEquals(item.text, actual.text); assertEquals(item.items, actual.items)
        }
        assertEquals("PreferenceItem(redacted)", values.first().toString())
        assertEquals("IosPreferencesPlan(redacted)", planned.toString())
    }
    @Test fun summariesAndAcceptedPlanAreSortedAndNeverContainRefusedOrUnknownValues() {
        val settings = """{"z_unknown":{"anything":true},"auth_salt":"SECRET","biometric_unlock":true,"ui_theme":"ISSUER","a_unknown":false,"ui_inactivity_lock_seconds":0}"""
        val plan = codec.plan(wire(settings, suffix = ",\"includesSecrets\":true"))
        assertNull(plan.error)
        assertEquals(listOf("ui_inactivity_lock_seconds", "ui_theme"), plan.values.map { it.key })
        assertEquals(0, plan.values.first().integerValue)
        assertEquals(listOf("a_unknown", "z_unknown"), plan.unknown)
        assertEquals(listOf("auth_salt", "biometric_unlock"), plan.refused)
        assertFalse(plan.toString().contains("SECRET"))
    }
    @Test fun malformedForeignAndPartlyInvalidDocumentsNeverYieldAnApplicablePrefix() {
        for (text in listOf("", "[]", "{", wire("{}", version = "true"), wire("{}", version = "1.0"),
            wire("[]"), wire("{}", suffix = ",\"includesSecrets\":\"true\""),
            wire("""{"ui_theme":"ISSUER","ui_inactivity_lock_seconds":true}"""),
            wire("""{"ui_inactivity_lock_seconds":2147483648}"""), wire("""{"ui_inactivity_lock_seconds":1.0}"""),
            wire("""{"ui_hide_issuer":1}"""), wire("""{"ui_theme":false}"""),
            wire("""{"ui_search_includes":["valid",false]}"""))) {
            val plan = codec.plan(text)
            assertNotNull(plan.error); assertTrue(plan.values.isEmpty()); assertTrue(plan.unknown.isEmpty()); assertTrue(plan.refused.isEmpty())
        }
        val foreign = codec.plan(wire("{}", platform = "desktop"))
        assertEquals("PLATFORM", foreign.error); assertEquals("desktop", foreign.source); assertTrue(foreign.values.isEmpty())
    }
    @Test fun typeBoundsAndFileBoundsApplyToBothImportAndExport() {
        val stringKey = "ui_theme"; val setKey = "ui_search_includes"
        assertNull(codec.export(listOf(PreferenceItem(stringKey, "STRING", text = "x".repeat(65536))), emptyList()).error)
        assertNotNull(codec.export(listOf(PreferenceItem(stringKey, "STRING", text = "x".repeat(65537))), emptyList()).error)
        assertNull(codec.export(listOf(PreferenceItem(setKey, "STRING_SET", items = List(256) { "x" })), emptyList()).error)
        assertNotNull(codec.export(listOf(PreferenceItem(setKey, "STRING_SET", items = List(257) { "x" })), emptyList()).error)
        assertNotNull(codec.export(listOf(PreferenceItem(stringKey, "BOOLEAN")), emptyList()).error)
        assertNotNull(codec.export(listOf(PreferenceItem("auth_salt", "STRING", text = "secret")), emptyList()).error)
        val repeated = PreferenceItem(stringKey, "STRING", text = "x")
        assertNotNull(codec.export(listOf(repeated, repeated), emptyList()).error)
        assertNotNull(codec.plan(wire("{" + (0..512).joinToString(",") { "\"unknown$it\":0" } + "}")).error)
        assertNotNull(codec.plan(" ".repeat(524289)).error)
        assertNotNull(codec.plan(wire("""{"ui_theme":"${"😀".repeat(32769)}"}""")).error)
        assertNull(codec.plan(wire("""{"ui_inactivity_lock_seconds":-2147483648}""")).error)
        assertNull(codec.plan(wire("""{"ui_inactivity_lock_seconds":2147483647}""")).error)
    }
    @Test fun exportDoesNotInventAbsentDefaultsAndEmptyPlansAreValid() {
        val exported = codec.export(emptyList(), codec.deviceBound)
        assertNull(exported.error); assertTrue(exported.accepted.isEmpty()); assertTrue(exported.unknown.isEmpty())
        assertEquals(emptyList(), codec.plan(exported.json!!).values)
        assertFalse(exported.json.contains("skipped"))
        assertNull(codec.kind("auth_salt")); assertNull(codec.kind("future"))
    }
}
