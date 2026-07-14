package com.stenodrop.android.queue

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueReducerTest {

    private fun job(id: String, status: JobStatus = JobStatus.Queued) =
        TranscriptionJob(id = id, displayName = "$id.wav", status = status)

    @Test
    fun `jobs added start in queued state`() {
        val state = QueueState(jobs = emptyList())

        val next = reduce(state, QueueAction.AddJobs(listOf(job("1"))))

        assertEquals(JobStatus.Queued, next.jobs.single().status)
    }

    @Test
    fun `starting the next queued job transitions it to transcribing`() {
        val state = QueueState(jobs = listOf(job("1"), job("2")))

        val next = reduce(state, QueueAction.StartNext)

        assertEquals(JobStatus.Transcribing, next.jobs[0].status)
        assertEquals(JobStatus.Queued, next.jobs[1].status)
    }

    @Test
    fun `only one job transcribes at a time (sequential)`() {
        val state = QueueState(
            jobs = listOf(job("1", JobStatus.Transcribing), job("2"))
        )

        val next = reduce(state, QueueAction.StartNext)

        // Already-active job untouched; second job stays queued because the
        // queue is strictly sequential.
        assertEquals(JobStatus.Transcribing, next.jobs[0].status)
        assertEquals(JobStatus.Queued, next.jobs[1].status)
    }

    @Test
    fun `completing a job marks it done with the saved filename`() {
        val state = QueueState(jobs = listOf(job("1", JobStatus.Transcribing)))

        val next = reduce(state, QueueAction.Complete(id = "1", savedFileName = "1.txt"))

        val updated = next.jobs.single()
        assertEquals(JobStatus.Done("1.txt"), updated.status)
    }

    @Test
    fun `failure on one job continues the batch, does not block next job`() {
        val state = QueueState(jobs = listOf(job("1", JobStatus.Transcribing), job("2")))

        val afterFail = reduce(state, QueueAction.Fail(id = "1", reason = "decode error"))
        val afterStart = reduce(afterFail, QueueAction.StartNext)

        assertEquals(JobStatus.Failed("decode error"), afterFail.jobs[0].status)
        assertEquals(JobStatus.Transcribing, afterStart.jobs[1].status)
    }

    @Test
    fun `cancel clears only queued jobs, leaves active and done jobs`() {
        val state = QueueState(
            jobs = listOf(
                job("1", JobStatus.Done("1.txt")),
                job("2", JobStatus.Transcribing),
                job("3", JobStatus.Queued),
                job("4", JobStatus.Queued),
            )
        )

        val next = reduce(state, QueueAction.CancelQueued)

        assertEquals(
            listOf(JobStatus.Done("1.txt"), JobStatus.Transcribing),
            next.jobs.map { it.status },
        )
    }

    @Test
    fun `cancel queued is a no-op when nothing is queued`() {
        val state = QueueState(jobs = listOf(job("1", JobStatus.Done("1.txt"))))

        val next = reduce(state, QueueAction.CancelQueued)

        assertEquals(state.jobs, next.jobs)
    }

    @Test
    fun `startNext is a no-op when a job is already transcribing`() {
        val state = QueueState(jobs = listOf(job("1", JobStatus.Transcribing), job("2")))

        val next = reduce(state, QueueAction.StartNext)

        assertEquals(state, next)
    }

    @Test
    fun `startNext is a no-op when queue is empty`() {
        val state = QueueState(jobs = emptyList())

        val next = reduce(state, QueueAction.StartNext)

        assertEquals(state, next)
    }

    @Test
    fun `addJobs appends to existing queue without disturbing order`() {
        val state = QueueState(jobs = listOf(job("1", JobStatus.Done("1.txt"))))

        val next = reduce(state, QueueAction.AddJobs(listOf(job("2"), job("3"))))

        assertEquals(listOf("1", "2", "3"), next.jobs.map { it.id })
    }
}
