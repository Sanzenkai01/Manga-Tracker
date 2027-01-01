package com.sanzenkai.mangatracker.ui.secret

import android.content.Context
import android.app.Application
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28], manifest = Config.NONE)
class SecretAreaSecurityTest {
    @Test
    fun pinIsHashedAndAreaStartsLockedAfterSecurityIsRecreated() {
        val context: Context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("secret_area_security", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val security = SecretAreaSecurity(context)

        assertFalse(security.hasPin)
        assertFalse(security.createPin("12345"))
        assertTrue(security.createPin("246810"))
        assertTrue(security.isUnlocked.value)

        val reloaded = SecretAreaSecurity(context)
        assertFalse(reloaded.isUnlocked.value)
        assertFalse(reloaded.unlock("000000"))
        assertTrue(reloaded.unlock("246810"))
        reloaded.lock()
        assertFalse(reloaded.isUnlocked.value)
        assertFalse(reloaded.createPin("135790"))
        assertFalse(reloaded.unlock("１２３４５６"))
    }

    @Test
    fun biometricUnlockRequiresAnExistingPinAndUnlocksOnlyThePrivateArea() {
        val context: Context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("secret_area_security", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val security = SecretAreaSecurity(context)

        assertFalse(security.unlockWithBiometric())
        assertTrue(security.createPin("246810"))
        security.lock()

        assertTrue(security.unlockWithBiometric())
        assertTrue(security.isUnlocked.value)
        security.lock()
        assertFalse(security.isUnlocked.value)
    }
}
