package com.linuxwff.jianmo.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTest {
    @Test fun articleIdValidation() {
        assertTrue(isSafeArticleId("550e8400-e29b-41d4-a716-446655440000"))
        assertTrue(isSafeArticleId("abc_DEF-123"))
        assertFalse(isSafeArticleId(""))
        assertFalse(isSafeArticleId("../evil"))
        assertFalse(isSafeArticleId("a/b"))
        assertFalse(isSafeArticleId("a.md"))
        assertFalse(isSafeArticleId("文章"))
        assertFalse(isSafeArticleId("a".repeat(129)))
    }

    @Test fun pinHashAndLegacyVerify() {
        val hashed = PinHasher.hashPin("1234")
        assertTrue(PinHasher.isHashed(hashed))
        assertTrue(PinHasher.verify("1234", hashed))
        assertFalse(PinHasher.verify("4321", hashed))
        assertTrue(PinHasher.verify("1234", "1234"))
        assertFalse(PinHasher.verify("x", "1234"))
        assertFalse(PinHasher.verify("", hashed))
    }
}
