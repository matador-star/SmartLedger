package com.smartledger.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.smartledger.app.collector.TransactionCorrelationCoordinator
import com.smartledger.app.di.CollectorEntryPoint
import dagger.hilt.android.EntryPointAccessors

class PendingExpenseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_CAPTURE_ID) ?: return Result.failure()
        val entry = EntryPointAccessors.fromApplication(applicationContext, CollectorEntryPoint::class.java)
        entry.transactionCorrelationCoordinator().flush(id)
        return Result.success()
    }
    companion object { const val KEY_CAPTURE_ID = "capture_id" }
}
