package com.smartledger.app.collector

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smartledger.app.di.CollectorEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PendingExpenseDecisionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pairId = intent.getStringExtra(EXTRA_PAIR_ID) ?: return
        val merge = intent.action == ACTION_MERGE
        if (intent.action != ACTION_MERGE && intent.action != ACTION_KEEP_BOTH) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                EntryPointAccessors.fromApplication(context.applicationContext, CollectorEntryPoint::class.java)
                    .transactionCorrelationCoordinator().resolve(pairId, merge)
            } finally { pending.finish() }
        }
    }
    companion object {
        const val ACTION_MERGE = "com.smartledger.app.MERGE_PENDING_EXPENSE"
        const val ACTION_KEEP_BOTH = "com.smartledger.app.KEEP_BOTH_PENDING_EXPENSE"
        const val EXTRA_PAIR_ID = "pair_id"
    }
}
