package br.com.meuassistenteia

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecureVaultInstrumentedTest {
    @Test fun credentialsRoundTripThroughKeystoreBackedEncryption() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val vault = SecureVault(context)
        val secret = "test-only-" + System.currentTimeMillis()
        vault.save("instrumentation:test", secret)
        assertEquals(secret, vault.get("instrumentation:test"))
        val stored = context.getSharedPreferences("secure_vault", 0).getString("instrumentation:test", null)
        assertNotEquals(secret, stored)
        vault.remove("instrumentation:test")
    }
}
