package br.com.meuassistenteia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class McpProtocolTest {
    @Test fun jsonRpcRequestHasRequiredEnvelope() {
        val request = McpProtocol.request(42, "tools/list")
        assertEquals("2.0", request.getString("jsonrpc"))
        assertEquals(42, request.getInt("id"))
        assertEquals("tools/list", request.getString("method"))
        assertTrue(request.has("params"))
    }

    @Test fun notificationsDoNotContainRequestId() {
        val notification = McpProtocol.notification("notifications/initialized")
        assertEquals("notifications/initialized", notification.getString("method"))
        assertFalse(notification.has("id"))
    }

    @Test fun modernProtocolMetadataIsAttachedToEveryRequest() {
        val request = McpProtocol.currentRequest(7, "tools/list")
        val metadata = request.getJSONObject("params").getJSONObject("_meta")
        assertEquals(McpProtocol.CURRENT_VERSION,
            metadata.getString("io.modelcontextprotocol/protocolVersion"))
        assertEquals("Meu Assistente IA", metadata.getJSONObject("io.modelcontextprotocol/clientInfo").getString("name"))
    }

    @Test fun legacyProtocolRemainsAvailableForFallback() {
        assertEquals("2025-11-25", McpProtocol.LEGACY_VERSION)
        assertEquals("2026-07-28", McpProtocol.CURRENT_VERSION)
    }
}
