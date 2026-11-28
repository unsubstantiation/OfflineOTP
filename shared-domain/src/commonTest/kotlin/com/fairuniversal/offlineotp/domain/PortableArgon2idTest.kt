package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals

/** Same algorithm on Native and JVM; fixed RFC 9106 section 5.3 vector, not self-comparison. */
class PortableArgon2idTest {
    @Test fun rfc9106WithSecretAndAssociatedData() {
        val result = PortableArgon2id().derive(ByteArray(32) { 1 }, ByteArray(16) { 2 }, 32, 3, 4, 32,
            ByteArray(8) { 3 }, ByteArray(12) { 4 })
        assertEquals("0d640df58d78766c08c037a34a8b53c9d01ef0452d75b65eb52520e96b01e659",
            result.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') })
    }
}
