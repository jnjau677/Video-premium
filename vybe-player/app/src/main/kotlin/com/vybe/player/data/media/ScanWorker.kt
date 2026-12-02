package com.vybe.player.data.media

import android.content.Context
import android.net.Uri
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.vybe.player.data.settings.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Background library refresh. Bounded, retrying, and cancellation-aware so a scan never
 * pins the CPU in the background forever.
 */
@HiltWorker
class ScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: MediaRepository,
    private val settingsRepository: SettingsRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val trees = inputData.getStringArray(KEY_TREES)
            ?.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
            ?: repository.persistedPermissions()

        return runCatching {
            val summary = repository.refresh(trees)
            settingsRepository.setLastScanAt(System.currentTimeMillis())
            Result.success(
                workDataOf(
                    KEY_ADDED to summary.added,
                    KEY_UPDATED to summary.updated,
                    KEY_FOUND to summary.found,
                    KEY_INACCESSIBLE to summary.inaccessible,
                )
            )
        }.getOrElse { error ->
            if (runAttemptCount >= MAX_RETRIES) Result.failure() else Result.retry().also {
                android.util.Log.w("ScanWorker", "Scan attempt ${runAttemptCount + 1} failed", error)
            }
        }
    }

    companion object {
        const val KEY_TREES = "trees"
        const val KEY_ADDED = "added"
        const val KEY_UPDATED = "updated"
        const val KEY_FOUND = "found"
        const val KEY_INACCESSIBLE = "inaccessible"
        private const val MAX_RETRIES = 3
        private const val UNIQUE_NAME = "vybe_library_scan"

        fun enqueue(context: Context, trees: List<Uri> = emptyList()) {
            val request = OneTimeWorkRequestBuilder<ScanWorker>()
                .setInputData(workDataOf(KEY_TREES to trees.map { it.toString() }.toTypedArray()))
                .setConstraints(
                    Constraints.Builder()
                        .setRequiresStorageNotLow(true)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_NAME,
                ExistingWorkPolicy.KEEP,
                request,
            )
        }
    }
}
