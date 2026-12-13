package com.fairuniversal.offlineotp.domain

/** Independent Argon2id key, Node/OpenSSL SSHBVLT2 AES-GCM envelope and upstream Rust sshboss1 reference. */
internal object SshBossVectors {
    const val token = "sshboss1\$EBESExQVFhcYGRobHB0eHzfSflhWKtrxw7CWXQ0tev2ZLbtAnV4q7VdVGwhxs1mlFY7+Uj/fcrlOxw/OFYgAoQ=="
    const val plain = "W3sidHlwZSI6IlNTSF9LRVkiLCJsYWJlbCI6ImtleSIsImlzc3VlciI6Imhvc3QiLCJzZWNyZXQiOiJBQUFBQUJTUUtWQkVZU0tEQUFBQUFCMlFLSkVWTVFLVUlVPT09PT09IiwiZnV0dXJlIjp7Im4iOjkwMDcxOTkyNTQ3NDA5OTN9fV0="
    const val encrypted = "U1NIQlZMVDIAAQIDBAUGBwgJCgsMDQ4PEBESExQVFhcYGRobluCxY7zBV0N8B+j5WFVHE1x8SMY74M+Yjyzp7OHB4iyQ8k3vP6ngRavAR5s6gi/DyvzhBQgySp1L5E3BQRWNF//W+UC0QNOLIUbTBtQuBMjbiu7sf6dyAuXduU8h0oRLvFPhxxHCCGERVDkhkcUN2DIeNlfi2t7cmYvz57gAS8ztaNXZ7YYFzakG+saFHaIlkqOLnlbA"
    const val derived = "+PMLjISIfSALgEoRirAuVIrmqasGGYqcM6vJbwyV1k4="
    fun bytes(text: String) = kotlin.io.encoding.Base64.Default.decode(text)
}
