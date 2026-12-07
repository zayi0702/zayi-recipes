package id.zayi.recipes.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Offline writes sync when signal returns. Latest change
 * wins. A crossed item never un-crosses itself: the queue
 * holds the newest value per item only.
 */
class WriteSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val secrets = SecretStore(applicationContext)
        if (!secrets.isLoggedIn) return Result.success()
        val api = Api(secrets)
        val local = LocalStore(applicationContext)
        var allDone = true
        for (write in local.queuedWrites()) {
            try {
                when (write.kind) {
                    "favourite" -> api.setFavourite(write.slug, write.value)
                    "checked" ->
                        api.setShoppingChecked(write.itemId, write.value)
                    "cooked" -> api.markCooked(write.slug, write.note)
                    "shopping-item" -> api.addShoppingItem(write.note)
                }
                local.clearQueued(write.key, write.at)
            } catch (e: ApiException) {
                if (e.signedOut) return Result.success()
                allDone = false
            } catch (e: Exception) {
                allDone = false
            }
        }
        return if (allDone) Result.success() else Result.retry()
    }
}

fun enqueueWriteSync(context: Context) {
    val request = OneTimeWorkRequestBuilder<WriteSyncWorker>()
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30,
            TimeUnit.SECONDS)
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(
        "write-sync", ExistingWorkPolicy.KEEP, request)
}
