package com.fairuniversal.offlineotp.desktop.control

import java.util.Base64
import com.fairuniversal.offlineotp.Utilities.MigrationProtobuf

/**
 * Desktop importer-test URI builder for the Google Authenticator migration wire format. The
 * byte-level protobuf encoding it delegates to lives in `:jvm-adapters`'s test fixtures
 * (`MigrationProtobuf`), shared with the core importer tests; this only assembles one
 * migration URI.
 */
internal object MigrationFixture {
    /** A one-account migration URI carrying [label] at batch position [partIndex] of 2. */
    fun migrationUri(partIndex: Int, label: String): String {
        val secret = byteArrayOf(0x48, 0x65, 0x6c, 0x6c, 0x6f, 0x21, partIndex.toByte(), 1, 2, 3)
        val account = MigrationProtobuf.fieldBytes(1, secret) +
            MigrationProtobuf.fieldBytes(2, label.toByteArray()) +
            MigrationProtobuf.fieldBytes(3, "Example".toByteArray()) +
            // Wire enums: algorithm 0 = SHA1, digits 1 = six digits, type 2 = TOTP.
            MigrationProtobuf.fieldVarint(4, 0) + MigrationProtobuf.fieldVarint(5, 1) + MigrationProtobuf.fieldVarint(6, 2)
        val payload = MigrationProtobuf.fieldBytes(1, account) +
            MigrationProtobuf.fieldVarint(2, 2) + MigrationProtobuf.fieldVarint(3, 2) + MigrationProtobuf.fieldVarint(4, partIndex.toLong()) + MigrationProtobuf.fieldVarint(5, 77)
        return "otpauth-migration://offline?data=" + Base64.getEncoder().encodeToString(payload)
    }
}
