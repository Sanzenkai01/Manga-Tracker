package com.sanzenkai.mangatracker.update

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInstaller
import com.sanzenkai.mangatracker.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class UpdateInstallReceiverTest {
    @Test
    fun pendingUserActionOpensAndroidConfirmationIntent() {
        val context = RuntimeEnvironment.getApplication()
        val confirmationIntent = Intent(context, MainActivity::class.java)
        val installResult = Intent()
            .putExtra(
                PackageInstaller.EXTRA_STATUS,
                PackageInstaller.STATUS_PENDING_USER_ACTION,
            )
            .putExtra(Intent.EXTRA_INTENT, confirmationIntent)

        UpdateInstallReceiver().onReceive(context, installResult)

        val launchedIntent = shadowOf(context).nextStartedActivity
        assertEquals(confirmationIntent.component, launchedIntent.component)
        assertTrue(
            launchedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0,
        )
    }
}
