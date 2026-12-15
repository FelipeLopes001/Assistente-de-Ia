package br.com.meuassistenteia

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityGuardsTest {
    @Test fun onlyHttpsEndpointsAreAccepted() {
        assertTrue(SecurityGuards.requireHttpsEndpoint("https://api.example.com/v1").isHttps)
        assertFalse(runCatching { SecurityGuards.requireHttpsEndpoint("http://api.example.com/v1") }.isSuccess)
        assertFalse(runCatching { SecurityGuards.requireHttpsEndpoint("file:///etc/passwd") }.isSuccess)
    }

    @Test fun credentialsAndQueryStringsAreRejectedInUrls() {
        assertFalse(runCatching { SecurityGuards.requireHttpsEndpoint("https://user:password@example.com/mcp") }.isSuccess)
        assertFalse(runCatching { SecurityGuards.requireHttpsEndpoint("https://example.com/mcp?token=secret") }.isSuccess)
    }

    @Test fun sensitiveValuesAreRedactedFromErrors() {
        val safe = SecurityGuards.safeError("Authorization: Bearer abc.def; api_key='sk-supersecret'")
        assertFalse(safe.contains("abc.def"))
        assertFalse(safe.contains("sk-supersecret"))
        assertTrue(safe.contains("[redigido]"))
    }

    @Test fun mcpFunctionNamesAreSanitizedAndBounded() {
        val name = SecurityGuards.safeToolName("server-123456789", "repo read/contents")
        assertTrue(name.startsWith("mcp_server12_repo_read_contents"))
        assertTrue(name.length <= 64)
    }
}
