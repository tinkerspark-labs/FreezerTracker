package app.tinkerspark.freezertracker

import android.app.job.JobParameters
import android.app.job.JobService
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** About twice a day, downloads a newer release ahead of time. It never installs. */
class UpdateJobService : JobService() {
    private var scope = MainScope()

    override fun onStartJob(params: JobParameters): Boolean {
        val updater = (application as FreezerApp).updater ?: return false
        // With nothing downloaded there is nothing to do: opening the app checks anyway.
        if (!updater.auto || !updater.downloadInBackground) return false
        scope = MainScope()
        scope.launch {
            updater.check(manual = false)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        scope.cancel()
        return false
    }
}
