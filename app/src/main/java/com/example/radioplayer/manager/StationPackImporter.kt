package com.example.radioplayer.manager

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class StationImportResult(
    val success: Boolean,
    val message: String,
    val importedGames: Set<String> = emptySet(),
    val importedStationsCount: Int = 0
)

/**
 * Importa pacotes `.zip` de estações ou jogos para `filesDir/radio_packs`.
 * Aceita 3 layouts no zip:
 * 1. `<Jogo>/<estacao>/logo.png` (pacote completo ou múltiplas estações)
 * 2. `<estacao>/logo.png` (estação única -> vai para `fallbackGameFolder`)
 * 3. `logo.png` na raiz (conteúdo direto da estação -> deriva nome do `.zip`)
 */
object StationPackImporter {

    private val IGNORED_PREFIXES = listOf("__MACOSX/", ".DS_Store", "Thumbs.db")

    fun importFromUri(
        context: Context,
        zipUri: Uri,
        fallbackGameFolder: String
    ): StationImportResult {
        val displayBaseName = resolveZipBaseName(context, zipUri)
        val tempRoot = File(context.cacheDir, "zip_import_${System.currentTimeMillis()}").apply { mkdirs() }

        return try {
            val extractedFiles = mutableListOf<String>()
            context.contentResolver.openInputStream(zipUri)?.use { rawStream ->
                ZipInputStream(rawStream).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val normalized = entry.name.replace('\\', '/').trimStart('/')
                        if (!entry.isDirectory && normalized.isNotEmpty() && !isIgnored(normalized)) {
                            val outFile = AssetStorage.resolveSafe(tempRoot, normalized)
                                ?: throw SecurityException("Unsafe zip entry: $normalized")
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                            extractedFiles.add(normalized)
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: return StationImportResult(false, "Could not open the selected ZIP file.")

            if (extractedFiles.isEmpty()) {
                return StationImportResult(false, "The ZIP file is empty.")
            }

            val logoPaths = extractedFiles.filter { it.endsWith("/logo.png") || it == "logo.png" }
            if (logoPaths.isEmpty()) {
                return StationImportResult(
                    false,
                    "No station found (expected at least one logo.png inside the ZIP)."
                )
            }

            val layout = detectPrefixMapping(logoPaths, fallbackGameFolder, displayBaseName)
            val destRoot = AssetStorage.importRoot(context)
            val importedGames = linkedSetOf<String>()
            var stationsCount = 0

            for (rel in extractedFiles) {
                val mappedRel = if (layout.prefixToInsert.isEmpty()) rel else "${layout.prefixToInsert}/$rel"
                val srcFile = AssetStorage.resolveSafe(tempRoot, rel) ?: continue
                val dstFile = AssetStorage.resolveSafe(destRoot, mappedRel) ?: continue
                dstFile.parentFile?.mkdirs()
                srcFile.copyTo(dstFile, overwrite = true)

                val segments = mappedRel.split('/')
                if (segments.size >= 3 && segments.last() == "logo.png" && segments[1] != "general") {
                    importedGames.add(segments[0])
                    stationsCount++
                }
            }

            val summary = if (stationsCount == 1) {
                "Imported 1 station into ${importedGames.firstOrNull() ?: fallbackGameFolder}."
            } else {
                "Imported $stationsCount stations (${importedGames.joinToString(", ")})."
            }
            StationImportResult(
                success = true,
                message = summary,
                importedGames = importedGames,
                importedStationsCount = stationsCount
            )
        } catch (e: Exception) {
            StationImportResult(false, "Import failed: ${e.message ?: "invalid ZIP"}")
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    internal data class ZipLayout(val prefixToInsert: String)

    internal fun detectPrefixMapping(
        logoPaths: List<String>,
        fallbackGameFolder: String,
        zipBaseName: String
    ): ZipLayout {
        val sample = logoPaths.first()
        val depth = sample.split('/').size
        return when {
            // Root-level logo.png -> insert `<game>/<station>`
            depth == 1 -> ZipLayout("${fallbackGameFolder.trim()}/${sanitizeId(zipBaseName)}")
            // `<station>/logo.png` -> insert `<game>`
            depth == 2 -> ZipLayout(fallbackGameFolder.trim())
            // `<game>/<station>/logo.png` (or deeper; keep as-is)
            else -> ZipLayout("")
        }
    }

    private fun isIgnored(path: String): Boolean {
        val fileName = path.substringAfterLast('/')
        return IGNORED_PREFIXES.any { path.startsWith(it, ignoreCase = true) || fileName.equals(it, ignoreCase = true) }
    }

    private fun resolveZipBaseName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)?.substringBeforeLast('.')
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return "custom_station"
    }

    internal fun sanitizeId(raw: String): String {
        return raw.lowercase()
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_')
            .ifEmpty { "custom_station" }
    }
}
