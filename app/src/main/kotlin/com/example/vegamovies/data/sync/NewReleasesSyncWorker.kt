package com.example.vegamovies.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.vegamovies.VegaMoviesApplication
import java.util.concurrent.TimeUnit

class NewReleasesSyncWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val app = applicationContext as? VegaMoviesApplication ?: return Result.success()
    val freshCount = app.repository.checkForNewReleases()
    return if (freshCount >= 0) Result.success() else Result.retry()
  }

  companion object {
    private const val WORK_NAME = "vega_new_releases_sync"

    fun schedule(context: Context) {
      val constraints =
        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
      val request =
        PeriodicWorkRequestBuilder<NewReleasesSyncWorker>(15, TimeUnit.MINUTES)
          .setConstraints(constraints)
          .build()
      WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
  }
}
