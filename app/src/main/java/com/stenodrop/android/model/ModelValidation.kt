package com.stenodrop.android.model

/** Minimum acceptable size for the ggml-small model download (~466MB expected). */
const val MIN_MODEL_BYTES: Long = 400L * 1024 * 1024

sealed class ModelValidationResult {
    data object Valid : ModelValidationResult()

    sealed class Invalid : ModelValidationResult() {
        data class BadHttpStatus(val status: Int) : Invalid()
        data class TooSmall(val byteSize: Long) : Invalid()
    }
}

/**
 * Validates a completed (or in-progress-checked) model download against the
 * two hard rules from the spec: HTTP 200, and a size comfortably larger than
 * a truncated/error-page download (> 400MB).
 *
 * HTTP status is checked first: a bad status is reported even if the byte
 * count would otherwise look large enough (e.g. an error page served over a
 * misconfigured CDN with a large body).
 */
fun validateDownload(httpStatus: Int, byteSize: Long): ModelValidationResult {
    if (httpStatus != 200) return ModelValidationResult.Invalid.BadHttpStatus(httpStatus)
    if (byteSize <= MIN_MODEL_BYTES) return ModelValidationResult.Invalid.TooSmall(byteSize)
    return ModelValidationResult.Valid
}
