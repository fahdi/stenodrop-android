package com.stenodrop.android.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelValidationTest {

    @Test
    fun `http 200 and large enough size is valid`() {
        val result = validateDownload(httpStatus = 200, byteSize = 466_000_000L)
        assertEquals(ModelValidationResult.Valid, result)
    }

    @Test
    fun `non-200 http status is invalid`() {
        val result = validateDownload(httpStatus = 404, byteSize = 466_000_000L)
        assertEquals(ModelValidationResult.Invalid.BadHttpStatus(404), result)
    }

    @Test
    fun `redirect status is invalid`() {
        val result = validateDownload(httpStatus = 302, byteSize = 466_000_000L)
        assertEquals(ModelValidationResult.Invalid.BadHttpStatus(302), result)
    }

    @Test
    fun `size at or below 400MB threshold is invalid (too small)`() {
        val result = validateDownload(httpStatus = 200, byteSize = 400L * 1024 * 1024)
        assertEquals(ModelValidationResult.Invalid.TooSmall(400L * 1024 * 1024), result)
    }

    @Test
    fun `size just above 400MB threshold is valid`() {
        val result = validateDownload(httpStatus = 200, byteSize = 400L * 1024 * 1024 + 1)
        assertEquals(ModelValidationResult.Valid, result)
    }

    @Test
    fun `zero byte size is invalid`() {
        val result = validateDownload(httpStatus = 200, byteSize = 0L)
        assertEquals(ModelValidationResult.Invalid.TooSmall(0L), result)
    }

    @Test
    fun `server error status is invalid`() {
        val result = validateDownload(httpStatus = 500, byteSize = 466_000_000L)
        assertEquals(ModelValidationResult.Invalid.BadHttpStatus(500), result)
    }

    @Test
    fun `bad status is reported even if size would be fine`() {
        val result = validateDownload(httpStatus = 403, byteSize = 500_000_000L)
        assertEquals(ModelValidationResult.Invalid.BadHttpStatus(403), result)
    }
}
