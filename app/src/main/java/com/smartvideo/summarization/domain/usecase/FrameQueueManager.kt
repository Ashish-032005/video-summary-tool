package com.smartvideo.summarization.domain.usecase

import com.smartvideo.summarization.utils.AppConstants
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sequential, back-pressured queue that runs jobs through [ProcessFrameUseCase]
 * with a 60-second timeout. On timeout it raises a UI prompt and waits for a
 * RETRY / SKIP decision from the user before proceeding.
 *
 * Counters are exposed reactively so the UI can show:
 *   - total received
 *   - total processed
 *   - "Processed X / Y"
 *
 * The queue itself runs on its own coroutine scope and is application-scoped.
 */
@Singleton
class FrameQueueManager @Inject constructor(
    private val processFrameUseCase: ProcessFrameUseCase
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val channel = Channel<FrameJob>(capacity = AppConstants.PROCESSING_QUEUE_CAPACITY)
    private var worker: Job? = null

    // ─── State flows ─────────────────────────────────────────────────────────
    private val _received = MutableStateFlow(0)
    val received: StateFlow<Int> = _received.asStateFlow()

    private val _processed = MutableStateFlow(0)
    val processed: StateFlow<Int> = _processed.asStateFlow()

    private val _results = MutableSharedFlow<PipelineResult>(extraBufferCapacity = 64)
    val results: SharedFlow<PipelineResult> = _results.asSharedFlow()

    private val _timeoutPrompts = MutableSharedFlow<TimeoutPrompt>(extraBufferCapacity = 16)
    val timeoutPrompts: SharedFlow<TimeoutPrompt> = _timeoutPrompts.asSharedFlow()

    /** Outstanding deferred decisions keyed by job id. */
    private val pendingDecisions = mutableMapOf<String, CompletableDeferred<TimeoutDecision>>()

    init { start() }

    fun start() {
        if (worker?.isActive == true) return
        worker = scope.launch { workerLoop() }
        Timber.i("FrameQueueManager started")
    }

    /** Offer a job to the queue. Returns false if the queue is full. */
    fun enqueue(job: FrameJob): Boolean {
        val ok = channel.trySend(job).isSuccess
        if (ok) _received.update { it + 1 }
        else Timber.w("Queue full — dropping frame ${job.id}")
        return ok
    }

    /** Called by UI when user picks Retry or Skip for a timed-out frame. */
    fun submitTimeoutDecision(jobId: String, decision: TimeoutDecision) {
        pendingDecisions.remove(jobId)?.complete(decision)
    }

    fun resetCounters() {
        _received.value = 0
        _processed.value = 0
    }

    private suspend fun workerLoop() {
        for (job in channel) {
            try {
                runOneJob(job)
            } catch (t: Throwable) {
                Timber.e(t, "workerLoop error for ${job.id}")
                _results.tryEmit(PipelineResult.Failed(job.id, t.message ?: "unknown error"))
            } finally {
                _processed.update { it + 1 }
            }
        }
    }

    private suspend fun runOneJob(job: FrameJob) {
        // 1st attempt with 1-minute timeout.
        var result = runWithTimeout(job, AppConstants.CAPTION_TIMEOUT_MS)
        if (result != null) { _results.tryEmit(result); return }

        // Timed out — prompt the UI and await the user's decision.
        val deferred = CompletableDeferred<TimeoutDecision>()
        pendingDecisions[job.id] = deferred
        _timeoutPrompts.tryEmit(TimeoutPrompt(job.id, thumbnailPath = null))
        val decision = deferred.await()

        when (decision) {
            TimeoutDecision.SKIP -> {
                val skipped = PipelineResult.Skipped(
                    jobId = job.id, thumbnailPath = null,
                    reason = "Skipped by user after timeout"
                )
                _results.tryEmit(skipped)
            }
            TimeoutDecision.RETRY -> {
                result = runWithTimeout(job, AppConstants.CAPTION_RETRY_TIMEOUT_MS)
                if (result != null) _results.tryEmit(result)
                else _results.tryEmit(
                    PipelineResult.Skipped(
                        jobId = job.id, thumbnailPath = null,
                        reason = "Skipped — retry also timed out"
                    )
                )
            }
        }
    }

    /** Returns the result on success, null on timeout, throws on hard failure. */
    private suspend fun runWithTimeout(job: FrameJob, timeoutMs: Long): PipelineResult? {
        return try {
            withTimeout(timeoutMs) { processFrameUseCase.run(job) }
        } catch (t: TimeoutCancellationException) {
            Timber.w("Job ${job.id} timed out after ${timeoutMs}ms")
            null
        } catch (t: Throwable) {
            Timber.e(t, "Job ${job.id} hard failed")
            PipelineResult.Failed(job.id, t.message ?: "error")
        }
    }

    fun shutdown() {
        worker?.cancel()
        channel.close()
        scope.cancel()
    }
}
