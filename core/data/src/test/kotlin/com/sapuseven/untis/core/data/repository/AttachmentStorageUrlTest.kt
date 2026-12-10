package com.sapuseven.untis.core.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AttachmentStorageUrlTest {
	@Test
	fun parsesUrlAndHeaders() {
		val body = """{"downloadUrl":"https://storage.example.com/file?sig=1","additionalHeaders":[{"key":"x-ms-blob-type","value":"BlockBlob"},{"key":"","value":"x"}]}"""
		val (url, headers) = UntisDirectMessageRepository.parseStorageUrl(body)!!
		assertEquals("https://storage.example.com/file?sig=1", url)
		assertEquals(mapOf("x-ms-blob-type" to "BlockBlob"), headers)
	}

	@Test
	fun missingUrlGivesNull() {
		assertNull(UntisDirectMessageRepository.parseStorageUrl("""{"additionalHeaders":[]}"""))
		assertNull(UntisDirectMessageRepository.parseStorageUrl("[]"))
	}
}
