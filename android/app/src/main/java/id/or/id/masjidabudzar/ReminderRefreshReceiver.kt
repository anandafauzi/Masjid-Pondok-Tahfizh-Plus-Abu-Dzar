package id.or.id.masjidabudzar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val repository = PrayerRepository(appContext)
                val prefs = repository.settings.prefsAfterMigration()
                PrayerReminderScheduler.scheduleNext(appContext, repository)
                SyncWorker.enqueueNow(appContext)
                if (prefs.notificationsEnabled) {
                    PrayerReminderService.start(appContext)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
