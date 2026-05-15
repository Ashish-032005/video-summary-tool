package com.smartvideo.summarization.domain.usecase

/** User choice when a frame caption times out. */
enum class TimeoutDecision { RETRY, SKIP }

/** Information about a pending timeout — surfaced to UI for prompt. */
data class TimeoutPrompt(val jobId: String, val thumbnailPath: String?)
