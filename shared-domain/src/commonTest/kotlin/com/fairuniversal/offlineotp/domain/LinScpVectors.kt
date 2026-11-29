package com.fairuniversal.offlineotp.domain

/** Independent Python argon2-cffi/OpenSSL AES-GCM known answer and Rust lscp1 reference. */
internal object LinScpVectors {
    const val token = "lscp1\$EBESExQVFhcYGRobHB0eH2O4ezzmYH370G39JNEWV3UKmNy5iaxBwNro1exoTvVdvdwtDnFxSYetybMyM3aAIA=="
    const val plain = "W3sidHlwZSI6IlNTSF9LRVkiLCJsYWJlbCI6ImtleSIsImlzc3VlciI6Imhvc3QiLCJzZWNyZXQiOiJBQUFBQUJTUUtWQkVZU0tEQUFBQUFCMlFLSkVWTVFLVUlVPT09PT09IiwiZnV0dXJlIjp7Im4iOjkwMDcxOTkyNTQ3NDA5OTN9fV0="
    const val encrypted = "TFNDUFZMVDIAAQIDBAUGBwgJCgsMDQ4PEBESExQVFhcYGRobluCxY7zBV0N8B+j5WFVHE1x8SMY74M+Yjyzp7OHB4iyQ8k3vP6ngRavAR5s6gi/DyvzhBQgySp1L5E3BQRWNF//W+UC0QNOLIUbTBtQuBMjbiu7sf6dyAuXduU8h0oRLvFPhxxHCCGERVDkhkcUN2DIeNlfi2t7cmYvz57gAS8ztaNXZ7Yb/Yjghiq1LxJwEA6U8Oaye"
    const val derived = "+PMLjISIfSALgEoRirAuVIrmqasGGYqcM6vJbwyV1k4="
    fun bytes(text: String) = kotlin.io.encoding.Base64.Default.decode(text)
}
