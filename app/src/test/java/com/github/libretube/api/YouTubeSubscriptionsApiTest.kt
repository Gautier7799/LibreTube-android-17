package com.github.libretube.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class YouTubeSubscriptionsApiTest {
    @Test
    fun parsesChannelIdNameAndAvatar() {
        val page = YouTubeSubscriptionsApi.parsePage(
            """
            {
              "items": [
                {
                  "snippet": {
                    "title": "Some Channel",
                    "resourceId": { "channelId": "UC123" },
                    "thumbnails": { "default": { "url": "https://example.com/a.jpg" } }
                  }
                }
              ],
              "nextPageToken": "NEXT"
            }
            """.trimIndent()
        )

        assertEquals(1, page.channels.size)
        assertEquals("UC123", page.channels[0].channelId)
        assertEquals("Some Channel", page.channels[0].name)
        assertEquals("https://example.com/a.jpg", page.channels[0].avatar)
        assertEquals("NEXT", page.nextPageToken)
    }

    @Test
    fun lastPageHasNoNextPageToken() {
        val page = YouTubeSubscriptionsApi.parsePage("""{ "items": [] }""")

        assertTrue(page.channels.isEmpty())
        assertNull(page.nextPageToken)
    }

    @Test
    fun entriesWithoutChannelIdAreSkipped() {
        val page = YouTubeSubscriptionsApi.parsePage(
            """
            {
              "items": [
                { "snippet": { "title": "no resource id" } },
                { "snippet": { "title": "blank id", "resourceId": { "channelId": "" } } },
                { "snippet": { "title": "kept", "resourceId": { "channelId": "UC999" } } },
                { "kind": "youtube#subscription" }
              ]
            }
            """.trimIndent()
        )

        assertEquals(1, page.channels.size)
        assertEquals("UC999", page.channels.single().channelId)
    }

    @Test
    fun missingTitleFallsBackToChannelIdAndMissingAvatarStaysNull() {
        val page = YouTubeSubscriptionsApi.parsePage(
            """{ "items": [ { "snippet": { "resourceId": { "channelId": "UC42" } } } ] }"""
        )

        val channel = page.channels.single()
        assertEquals("UC42", channel.name)
        assertNull(channel.avatar)
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val page = YouTubeSubscriptionsApi.parsePage(
            """
            {
              "kind": "youtube#subscriptionListResponse",
              "pageInfo": { "totalResults": 1, "resultsPerPage": 5 },
              "items": [
                {
                  "kind": "youtube#subscription",
                  "id": "abc",
                  "snippet": {
                    "publishedAt": "2024-01-01T00:00:00Z",
                    "title": "Channel",
                    "resourceId": { "kind": "youtube#channel", "channelId": "UC7" }
                  }
                }
              ]
            }
            """.trimIndent()
        )

        assertEquals("UC7", page.channels.single().channelId)
    }

    @Test
    fun malformedBodyIsReportedAsIoException() {
        assertThrows(IOException::class.java) {
            YouTubeSubscriptionsApi.parsePage("<html>not json</html>")
        }
    }
}
