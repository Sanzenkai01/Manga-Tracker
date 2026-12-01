package com.sanzenkai.mangatracker.update

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.IntentCompat
import com.sanzenkai.mangatracker.R
import java.io.File
import java.io.IOException

object AppUpdateInstaller {
    fun install(context: Context, apkFile: File): AppUpdateInstallResult {
        if (!apkFile.isFile || !apkFile.canRead() || apkFile.length() == 0L) {
            throw IOException("The downloaded update file is missing or unreadable.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return AppUpdateInstallResult.UNKNOWN_SOURCES_SETTINGS_OPENED
        }

        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        val sessionId = packageInstaller.createSession(params)
        var sessionCommitted = false
        try {
            val session = packageInstaller.openSession(sessionId)
            try {
                session.openWrite("manga-tracker-update.apk", 0, apkFile.length()).use { output ->
                    apkFile.inputStream().use { input ->
                        input.copyTo(output)
                    }
                    session.fsync(output)
                }
                val intent = Intent(context, UpdateInstallReceiver::class.java)
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(pendingIntent.intentSender)
                sessionCommitted = true
            } finally {
                session.close()
            }
        } finally {
            if (!sessionCommitted) {
                packageInstaller.abandonSession(sessionId)
            }
        }
        return AppUpdateInstallResult.INSTALL_REQUESTED
    }
}

enum class AppUpdateInstallResult {
    INSTALL_REQUESTED,
    UNKNOWN_SOURCES_SETTINGS_OPENED,
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmationIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java,
                )
                if (confirmationIntent == null) {
                    android.util.Log.e(TAG, "Package installer omitted its confirmation intent.")
                    Toast.makeText(
                        context,
                        R.string.app_update_install_error,
                        Toast.LENGTH_LONG,
                    ).show()
                } else {
                    try {
                        context.startActivity(
                            confirmationIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } catch (error: ActivityNotFoundException) {
                        android.util.Log.e(TAG, "Could not open the package installer confirmation.", error)
                        Toast.makeText(
                            context,
                            R.string.app_update_install_error,
                            Toast.LENGTH_LONG,
                        ).show()
                    } catch (error: SecurityException) {
                        android.util.Log.e(TAG, "Could not open the package installer confirmation.", error)
                        Toast.makeText(
                            context,
                            R.string.app_update_install_error,
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            }
            else -> {
                android.util.Log.w(TAG, "APK install status $status: $message")
                Toast.makeText(
                    context,
                    R.string.app_update_install_failed,
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private companion object {
        const val TAG = "MangaTrackerUpdate"
    }
}
