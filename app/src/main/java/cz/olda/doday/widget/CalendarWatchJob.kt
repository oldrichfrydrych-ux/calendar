package cz.olda.doday.widget

import android.app.job.JobParameters
import android.app.job.JobService

/**
 * The calendar changed somewhere: redraw every widget, then ask to be told again.
 *
 * A content-trigger job is a one-shot — the system hands it the uris that changed and forgets
 * it — so the last thing it does is schedule itself afresh. Without that line the widgets would
 * notice exactly one change after the first widget was placed and then never again.
 */
class CalendarWatchJob : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        refreshWidgets(applicationContext)
        scheduleCalendarWatch(applicationContext)
        // The work is a broadcast apiece; there is nothing left running when this returns.
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false
}
