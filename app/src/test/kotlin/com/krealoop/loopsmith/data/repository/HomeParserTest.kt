package com.krealoop.loopsmith.data.repository

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.krealoop.loopsmith.data.model.HomeLayout
import com.krealoop.loopsmith.data.network.model.GetAiCategoryListResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Use the real response of the test server (`app/src/test/resources/samples`) to verify the home page parsing:
 * Category title, grouping order, card fields (id / name / points / cover), and layout tab.
 */
class HomeParserTest {

    private val gson = Gson()

    private fun load(name: String): String =
        checkNotNull(javaClass.classLoader?.getResource("samples/$name")) {
            "missing test resource samples/$name"
        }.readText()

    private fun response(name: String): GetAiCategoryListResponse =
        gson.fromJson(load(name), GetAiCategoryListResponse::class.java)

    @Test
    fun `maps video category into sections and cards`() {
        val feed = HomeParser.mapFeed(response("category_video.json"))

        assertEquals("Video", feed.title)
        assertEquals(1, feed.pageStyle)
        assertEquals(4, feed.sections.size)

        val first = feed.sections.first()
        assertEquals("k1", first.title)
        assertEquals(60L, first.listType)
        assertEquals(2, first.style)
        assertEquals(8, first.items.size)

        val card = first.items.first()
        assertEquals(332L, card.id)
        assertEquals("Swap Clothes", card.name)
        assertEquals(1.0, card.credits, 0.0)
        assertTrue(card.imageUrl.startsWith("https://"))
        assertTrue(card.models.isNotEmpty())
        // In the test data xikouybqkva is the webp preview image, not the video
        assertFalse(card.hasVideo)
    }

    @Test
    fun `discover category keeps server section order and styles`() {
        val feed = HomeParser.mapFeed(response("category_discover.json"))

        assertEquals("Discover", feed.title)
        assertEquals(0, feed.pageStyle)
        assertEquals(
            listOf("Top", "k2", "k3", "k1", "hot1", "hot2"),
            feed.sections.map { it.title },
        )
        assertEquals(3, feed.sections.first().style)
        assertEquals(8L, feed.sections.first().listType)
        // The hot series is a single banner card
        assertTrue(feed.sections.filter { it.style == 0 }.all { it.items.size == 1 })
    }

    @Test
    fun `photo category maps style 4 sections and detects cover videos`() {
        val feed = HomeParser.mapFeed(response("category_photo.json"))

        assertEquals("Photo", feed.title)
        assertEquals(1, feed.pageStyle)
        assertEquals(2, feed.sections.size)
        assertTrue(feed.sections.all { it.style == 4 })
        assertTrue(feed.sections.all { it.items.isNotEmpty() })

        val allCards = feed.sections.flatMap { it.items }
        assertTrue(allCards.any { it.hasVideo && it.playableUrl?.endsWith(".mp4") == true })
    }

    @Test
    fun `layout parses tabs title type and default index`() {
        val layout = HomeParser.parseLayout(JsonParser.parseString(LAYOUT_JSON))

        assertEquals(listOf("Hot", "Video", "Photo"), layout.tabs.map { it.title })
        assertEquals(listOf(3L, 1L, 4L), layout.tabs.map { it.categoryType })
        assertEquals(1, layout.defaultIndex)
    }

    @Test
    fun `layout falls back when payload is not the expected shape`() {
        val layout = HomeParser.parseLayout(JsonParser.parseString("""{"foo":1}"""))
        assertEquals(HomeLayout.FALLBACK.tabs, layout.tabs)
        assertEquals(HomeLayout.FALLBACK.defaultIndex, layout.defaultIndex)
    }

    private companion object {
        /** Real responses from test server /tdnstehvqsy (tnvykmtxwho part). */
        const val LAYOUT_JSON = """
            {"bfiyxfjkuu":[
              {"nizobbhzxrbvvw":0,"pkbxbomlue":3,"wjzjmqfueg":"Hot"},
              {"nizobbhzxrbvvw":1,"pkbxbomlue":1,"wjzjmqfueg":"Video"},
              {"nizobbhzxrbvvw":2,"pkbxbomlue":4,"wjzjmqfueg":"Photo"}
            ],"copobqqgdwqho":1}
        """
    }
}