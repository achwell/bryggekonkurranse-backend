package no.bryggerkonkurranse.util

import java.security.MessageDigest
import java.util.HexFormat

fun credentialDigest(value: String): String =
    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)))
