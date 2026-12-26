package com.example.radioplayer.manager

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/**
 * Unifica leitura de assets empacotados no APK e pacotes importados/copiados
 * em armazenamento do app (`filesDir/radio_packs` e `externalFilesDir/radio_packs`),
 * mantendo os mesmos caminhos relativos (`<Jogo>/<Estação>/...`).
 */
object AssetStorage {

    private const val PACKS_DIR_NAME = "radio_packs"

    fun importRoot(context: Context): File {
        return File(context.filesDir, PACKS_DIR_NAME).apply { mkdirs() }
    }

    fun externalRoots(context: Context): List<File> {
        val roots = mutableListOf<File>()
        context.getExternalFilesDir(null)?.let { roots.add(File(it, PACKS_DIR_NAME)) }
        roots.add(File(context.filesDir, PACKS_DIR_NAME))
        return roots
    }

    fun resolveSafe(root: File, relativePath: String): File? {
        val clean = relativePath.trim().trimStart('/', '\\').replace('\\', '/')
        if (clean.isEmpty()) return root
        val target = File(root, clean)
        val rootCanonical = root.canonicalPath
        val targetCanonical = target.canonicalPath
        return if (targetCanonical == rootCanonical || targetCanonical.startsWith(rootCanonical + File.separator)) {
            target
        } else {
            null
        }
    }

    fun findExternalFile(context: Context, path: String): File? {
        val clean = path.trim().removePrefix("/")
        for (root in externalRoots(context)) {
            val candidate = resolveSafe(root, clean) ?: continue
            if (candidate.isFile) return candidate
        }
        return null
    }

    fun exists(context: Context, path: String): Boolean {
        if (findExternalFile(context, path) != null) return true
        val clean = path.trim().removePrefix("/")
        val parent = clean.substringBeforeLast('/', "")
        val name = clean.substringAfterLast('/')
        return try {
            val entries = context.assets.list(parent) ?: return false
            name in entries
        } catch (e: Exception) {
            false
        }
    }

    fun list(context: Context, path: String): List<String> {
        val clean = path.trim().removePrefix("/").trimEnd('/')
        val merged = linkedSetOf<String>()

        for (root in externalRoots(context)) {
            val dir = resolveSafe(root, clean) ?: continue
            if (dir.isDirectory) {
                dir.list()?.forEach { merged.add(it) }
            }
        }

        try {
            context.assets.list(clean)?.forEach { merged.add(it) }
        } catch (_: Exception) {
        }

        return merged.sorted()
    }

    fun open(context: Context, path: String): InputStream {
        findExternalFile(context, path)?.let { return FileInputStream(it) }
        return context.assets.open(path.trim().removePrefix("/"))
    }

    fun toUri(context: Context, path: String): Uri {
        findExternalFile(context, path)?.let { return Uri.fromFile(it) }
        val cleanPath = path.trim().removePrefix("/")
        return "asset:///$cleanPath".toUri()
    }

    fun isImportedStation(context: Context, gameFolder: String, stationId: String): Boolean {
        return externalRoots(context).any { root ->
            val stationDir = resolveSafe(root, "$gameFolder/$stationId")
            stationDir != null && stationDir.isDirectory && File(stationDir, "logo.png").isFile
        }
    }

    fun deleteImportedStation(context: Context, gameFolder: String, stationId: String): Boolean {
        var deleted = false
        for (root in externalRoots(context)) {
            val stationDir = resolveSafe(root, "$gameFolder/$stationId") ?: continue
            if (stationDir.isDirectory && stationDir.deleteRecursively()) {
                deleted = true
                val gameDir = stationDir.parentFile
                if (gameDir != null && gameDir.isDirectory && (gameDir.list()?.isEmpty() == true)) {
                    gameDir.delete()
                }
            }
        }
        return deleted
    }
}
