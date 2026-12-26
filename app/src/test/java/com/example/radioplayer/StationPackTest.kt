package com.example.radioplayer

import com.example.radioplayer.manager.AssetStorage
import com.example.radioplayer.manager.StationPackImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class StationPackTest {

    @Test
    fun resolveSafe_blocksDirectoryTraversal() {
        val root = File("build/tmp/test_packs_root").absoluteFile
        assertNotNull(AssetStorage.resolveSafe(root, "GTA San Andreas/flash_fm/logo.png"))
        assertNull(AssetStorage.resolveSafe(root, "../secret.txt"))
        assertNull(AssetStorage.resolveSafe(root, "GTA/../../escape"))
    }

    @Test
    fun detectPrefixMapping_handlesAllThreeZipLayouts() {
        assertEquals(
            "GTA San Andreas/flash_fm",
            StationPackImporter.detectPrefixMapping(
                logoPaths = listOf("logo.png"),
                fallbackGameFolder = "GTA San Andreas",
                zipBaseName = "Flash FM!"
            ).prefixToInsert
        )

        assertEquals(
            "GTA San Andreas",
            StationPackImporter.detectPrefixMapping(
                logoPaths = listOf("flash_fm/logo.png"),
                fallbackGameFolder = "GTA San Andreas",
                zipBaseName = "flash_fm"
            ).prefixToInsert
        )

        assertEquals(
            "",
            StationPackImporter.detectPrefixMapping(
                logoPaths = listOf("GTA V/non_stop_pop/logo.png"),
                fallbackGameFolder = "GTA San Andreas",
                zipBaseName = "pack"
            ).prefixToInsert
        )
    }
}
