package com.stenodrop.android.queue

/** Per-job lifecycle state. */
sealed class JobStatus {
    data object Queued : JobStatus()
    data object Transcribing : JobStatus()

    /**
     * [savedFileUri] is optional (defaults to null) so QueueReducerTest's
     * existing `Done(savedFileName)` construction keeps compiling unchanged;
     * production code fills it in so the transcript screen can re-open the
     * saved .txt via SAF.
     */
    data class Done(val savedFileName: String, val savedFileUri: String? = null) : JobStatus()
    data class Failed(val reason: String) : JobStatus()
}

data class TranscriptionJob(
    val id: String,
    val displayName: String,
    val status: JobStatus = JobStatus.Queued,
)

data class QueueState(
    val jobs: List<TranscriptionJob> = emptyList(),
)

sealed class QueueAction {
    data class AddJobs(val jobs: List<TranscriptionJob>) : QueueAction()

    /** Promote the next Queued job to Transcribing. No-op if one is already active or none queued. */
    data object StartNext : QueueAction()

    data class Complete(val id: String, val savedFileName: String, val savedFileUri: String? = null) : QueueAction()

    data class Fail(val id: String, val reason: String) : QueueAction()

    /** Drop all still-Queued jobs; leaves active/done/failed jobs untouched. */
    data object CancelQueued : QueueAction()
}

/**
 * Pure state machine for the transcription batch queue. Sequential by
 * construction: [QueueAction.StartNext] only promotes a job when no job is
 * currently [JobStatus.Transcribing]. A failure on the active job does not
 * halt the batch — the caller is expected to dispatch [QueueAction.StartNext]
 * again afterward to continue with the next queued job.
 */
fun reduce(state: QueueState, action: QueueAction): QueueState = when (action) {
    is QueueAction.AddJobs -> state.copy(jobs = state.jobs + action.jobs)

    is QueueAction.StartNext -> {
        val hasActive = state.jobs.any { it.status is JobStatus.Transcribing }
        val nextIndex = state.jobs.indexOfFirst { it.status is JobStatus.Queued }
        if (hasActive || nextIndex == -1) {
            state
        } else {
            state.copy(
                jobs = state.jobs.mapIndexed { i, job ->
                    if (i == nextIndex) job.copy(status = JobStatus.Transcribing) else job
                }
            )
        }
    }

    is QueueAction.Complete -> state.copy(
        jobs = state.jobs.map {
            if (it.id == action.id) {
                it.copy(status = JobStatus.Done(action.savedFileName, action.savedFileUri))
            } else {
                it
            }
        }
    )

    is QueueAction.Fail -> state.copy(
        jobs = state.jobs.map {
            if (it.id == action.id) it.copy(status = JobStatus.Failed(action.reason)) else it
        }
    )

    is QueueAction.CancelQueued -> state.copy(
        jobs = state.jobs.filterNot { it.status is JobStatus.Queued }
    )
}
