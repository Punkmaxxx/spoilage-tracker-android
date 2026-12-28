package com.grocerysuite.core.outbox

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.grocerysuite.core.GroceryCore
import com.grocerysuite.core.api.ApiClient
import com.grocerysuite.core.api.NetworkException
import com.grocerysuite.core.data.AppDatabase
import com.grocerysuite.core.data.OutboxEntity
import com.grocerysuite.core.model.newOpId
import com.grocerysuite.core.model.str
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

data class OutboxFlushResult(
    val synced: Int,
    val dropped: Int,
    val stopped: Boolean,
    val error: String? = null
)

object SyncEvents {
    val flushed = MutableSharedFlow<OutboxFlushResult>(extraBufferCapacity = 8)

    fun notify(result: OutboxFlushResult) {
        flushed.tryEmit(result)
    }
}

/**
 * Durable FIFO outbox mirroring web/public/outbox.js semantics:
 *  2xx -> remove; offline/401 -> stop and keep; other 4xx -> drop; 5xx -> stop/keep.
 * Server-side op_id caching makes retries idempotent.
 */
class Outbox(
    private val db: AppDatabase,
    private val api: ApiClient,
    private val scheduleFlush: () -> Unit
) {
    private val mutex = Mutex()
    val countFlow: Flow<Int> = db.outboxDao().observeCount()

    suspend fun enqueue(method: String, path: String, body: JSONObject): String =
        enqueueWithId(method, path, body, newOpId())

    suspend fun enqueueWithId(method: String, path: String, body: JSONObject, opId: String): String {
        val copy = JSONObject(body.toString())
        val effectiveId = (copy.str("op_id").ifBlank { opId }).also { copy.put("op_id", it) }
        db.outboxDao().insert(
            OutboxEntity(
                opId = effectiveId,
                method = method.uppercase(),
                path = path,
                bodyJson = copy.toString(),
                createdAt = System.currentTimeMillis()
            )
        )
        scheduleFlush()
        return effectiveId
    }

    suspend fun list(): List<OutboxEntity> = db.outboxDao().listAll()

    suspend fun clear() = db.outboxDao().clear()

    suspend fun flush(): OutboxFlushResult = mutex.withLock {
        var synced = 0
        var dropped = 0
        var stopped = false
        var error: String? = null
        val ops = db.outboxDao().listAll()
        for (op in ops) {
            val body = try {
                JSONObject(op.bodyJson)
            } catch (_: Exception) {
                JSONObject()
            }
            try {
                val response = api.raw(op.method, op.path, body)
                when {
                    response.code in 200..299 -> {
                        db.outboxDao().delete(op.opId)
                        synced += 1
                    }
                    response.code == 401 -> {
                        stopped = true
                        error = response.message
                        break
                    }
                    response.code in 400..499 -> {
                        // Permanently rejected op: drop so it cannot block the queue.
                        db.outboxDao().delete(op.opId)
                        dropped += 1
                    }
                    else -> {
                        db.outboxDao().bumpAttempt(op.opId, response.message)
                        stopped = true
                        error = response.message
                        break
                    }
                }
            } catch (e: NetworkException) {
                db.outboxDao().bumpAttempt(op.opId, e.message ?: "offline")
                stopped = true
                error = e.message
                break
            } catch (e: Exception) {
                db.outboxDao().bumpAttempt(op.opId, e.message ?: "error")
                stopped = true
                error = e.message
                break
            }
        }
        val result = OutboxFlushResult(synced, dropped, stopped, error)
        if (synced > 0 || dropped > 0) SyncEvents.notify(result)
        result
    }
}

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            GroceryCore.get(applicationContext).flushOutbox()
            Result.success()
        } catch (_: Exception) {
            Result.success()
        }
    }
}
