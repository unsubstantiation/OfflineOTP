package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class EntryRecordWriterTest {
    private fun written(kind: EntryRecordKind, period: Int = 30, digits: Int = 6, counter: Long = 0, pin: String = "",
                        hiddenLabel: String = "", visible: Boolean = false, ssh: SshDestination? = null,
                        extensions: Map<String, String> = emptyMap()): String =
        EntryRecordWriter.write(EntryParameters(kind, EntryRecordAlgorithm.SHA1, period, digits, counter),
            EntryMetadata("ACME", "alice", hiddenLabel, 5, 7, visible), "1234567890".encodeToByteArray(), "Default", pin, ssh, extensions)

    private fun keysAfterUsage(json: String): List<String> =
        (EntryJsonText.parse(json) as EntryObject).fields.keys.toList().let { it.subList(it.indexOf("used_frequency") + 1, it.size) }

    @Test fun theStoredTextHasOneFieldOrder() = assertEquals(
        """{"secret":"GEZDGNBVGY3TQOJQ","issuer":"ACME","label":"alice","digits":6,"type":"TOTP","algorithm":"SHA1",""" +
            """"thumbnail":"Default","last_used":5,"used_frequency":7,"period":60}""", written(EntryRecordKind.TOTP, period = 60))

    @Test fun eachKindWritesOnlyTheFieldsItUsesAndNoDefaults() {
        assertEquals(listOf("counter"), keysAfterUsage(written(EntryRecordKind.HOTP, counter = 42)))
        assertEquals(emptyList(), keysAfterUsage(written(EntryRecordKind.STEAM, digits = 5)))
        assertEquals(listOf("period"), keysAfterUsage(written(EntryRecordKind.STEAM, digits = 5, period = 60)))
        assertEquals(emptyList(), keysAfterUsage(written(EntryRecordKind.MOTP)))
        assertEquals(listOf("pin"), keysAfterUsage(written(EntryRecordKind.MOTP, pin = "1234")))
        assertEquals(listOf("period"), keysAfterUsage(written(EntryRecordKind.TOTP, pin = "1234")))
        assertEquals(listOf("hidden_label", "details_visible"),
            keysAfterUsage(written(EntryRecordKind.NOTE, hiddenLabel = "hidden", visible = true)))
        val ssh = SshEntryCodec().destination("host", 2222, "alice", "secret")
        assertEquals(listOf("ssh_host", "ssh_port", "ssh_username", "ssh_password"), keysAfterUsage(written(EntryRecordKind.SSH_KEY, ssh = ssh)))
        assertEquals(listOf("ssh_host"), keysAfterUsage(written(EntryRecordKind.SSH_KEY, ssh = SshEntryCodec().destination("host", 0, "", ""))))
        assertEquals(emptyList(), keysAfterUsage(written(EntryRecordKind.NOTE, ssh = ssh)))
    }

    @Test fun unknownFieldsKeepTheirTextFollowInNameOrderAndNeverReplaceAKnownOne() {
        val json = written(EntryRecordKind.NOTE, extensions = mapOf("z" to "1", "future" to "{\"n\":9007199254740993}", "label" to "\"stolen\""))
        assertTrue(json.endsWith("\"used_frequency\":7,\"future\":{\"n\":9007199254740993},\"z\":1}"), json)
        assertTrue("\"label\":\"alice\"" in json)
    }

    @Test fun textThatCannotBeStoredIsRefused() {
        assertFailsWith<IllegalArgumentException> {
            EntryRecordWriter.write(EntryParameters(EntryRecordKind.TOTP, EntryRecordAlgorithm.SHA1, 30, 6, 0),
                EntryMetadata("x".repeat(1025), "alice", "", 0, 0, false), byteArrayOf(1), "Default", "", null, emptyMap())
        }
    }
}
