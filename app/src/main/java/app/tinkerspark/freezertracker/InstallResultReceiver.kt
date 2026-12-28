package app.tinkerspark.freezertracker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/** Hears how an install the updater started is going. Only the system can reach it (not exported). */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updater = (context.applicationContext as FreezerApp).updater ?: return
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirm != null && updater.visible) {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else {
                    updater.installBlocked()
                }
            }
            // The new version replaces this process.
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> updater.installCancelled()
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> updater.installFailed(
                "This version does not support your phone. Keep the one you have."
            )
            PackageInstaller.STATUS_FAILURE_CONFLICT -> updater.installFailed(
                "This copy is signed differently from the new one. Export a backup, uninstall, install the new APK, then import."
            )
            PackageInstaller.STATUS_FAILURE_STORAGE -> updater.installFailed("There is not enough space on the phone.")
            else -> updater.installFailed(
                "Android could not install it. " + intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
            )
        }
    }
}
