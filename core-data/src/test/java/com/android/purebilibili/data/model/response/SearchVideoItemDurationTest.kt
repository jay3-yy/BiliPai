package com.android.purebilibili.data.model.response

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchVideoItemDurationTest {
    @Test
    fun webSearchConvertsMultipartAndPlainDurationsToSeconds() {
        val cases = mapOf(
            """{"duration":"共3集 135:32"}""" to 8_132,
            """{"duration":"共8集 328:28"}""" to 19_708,
            """{"duration":"06:07:08"}""" to 22_028,
            """{"duration":"05:30"}""" to 330,
            """{"duration":32}""" to 32,
        )
        cases.forEach { (payload, expectedSeconds) ->
            val video = Json.decodeFromString(SearchVideoItem.serializer(), payload).toVideoItem()
            assertEquals(payload, expectedSeconds, video.duration)
        }
    }
}
