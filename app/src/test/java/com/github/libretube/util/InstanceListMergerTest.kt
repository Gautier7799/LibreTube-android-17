package com.github.libretube.util

import com.github.libretube.api.obj.PipedInstance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstanceListMergerTest {
    private fun instance(name: String, url: String) = PipedInstance(name = name, apiUrl = url)

    @Test
    fun customInstanceWinsOverBundledWithTheSameUrl() {
        val merged = InstanceListMerger.merge(
            custom = listOf(instance("my server", "https://pipedapi.ducks.party")),
            bundled = listOf(instance("ducks.party", "https://pipedapi.ducks.party")),
            fetched = emptyList(),
            selectedApiUrl = ""
        )

        assertEquals(1, merged.size)
        assertEquals("my server", merged.first().name)
    }

    @Test
    fun duplicatesAreIgnoredRegardlessOfTrailingSlashAndCase() {
        val merged = InstanceListMerger.merge(
            custom = listOf(instance("custom", "https://Api.Example.com/")),
            bundled = listOf(instance("bundled", "https://api.example.com")),
            fetched = listOf(instance("fetched", "https://API.example.com/")),
            selectedApiUrl = ""
        )

        assertEquals(1, merged.size)
        assertEquals("custom", merged.first().name)
    }

    @Test
    fun selectedInstanceIsAddedWhenNoListContainsIt() {
        val merged = InstanceListMerger.merge(
            custom = emptyList(),
            bundled = listOf(instance("ducks.party", "https://pipedapi.ducks.party")),
            fetched = emptyList(),
            selectedApiUrl = "https://pipedapi.kavin.rocks"
        )

        val selected = merged.single { it.apiUrl == "https://pipedapi.kavin.rocks" }
        assertEquals("pipedapi.kavin.rocks", selected.name)
        assertTrue(selected.isCurrentlyDown)
    }

    @Test
    fun selectedInstanceIsNotDuplicatedWhenItIsAlreadyListed() {
        val merged = InstanceListMerger.merge(
            custom = emptyList(),
            bundled = listOf(instance("ducks.party", "https://pipedapi.ducks.party")),
            fetched = emptyList(),
            selectedApiUrl = "https://pipedapi.ducks.party/"
        )

        assertEquals(1, merged.size)
        assertEquals("ducks.party", merged.first().name)
    }

    @Test
    fun resultIsSortedByNameIgnoringCase() {
        val merged = InstanceListMerger.merge(
            custom = listOf(instance("zeta", "https://zeta.example.com")),
            bundled = listOf(instance("Alpha", "https://alpha.example.com")),
            fetched = listOf(instance("beta", "https://beta.example.com")),
            selectedApiUrl = ""
        )

        assertEquals(listOf("Alpha", "beta", "zeta"), merged.map { it.name })
    }

    @Test
    fun blankSelectedUrlAddsNothing() {
        val merged = InstanceListMerger.merge(
            custom = emptyList(),
            bundled = listOf(instance("ducks.party", "https://pipedapi.ducks.party")),
            fetched = emptyList(),
            selectedApiUrl = "  "
        )

        assertEquals(1, merged.size)
    }
}
