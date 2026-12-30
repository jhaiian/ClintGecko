package com.jhaiian.clint.downloads.torrent

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.IOException

internal object TorrentStore {

    private const val METADATA_SUFFIX = ".torrent"
    private const val RESUME_SUFFIX = ".resume"

    fun folder(context: Context): File = File(context.filesDir, "torrents").apply { mkdirs() }

    private fun metadataFile(context: Context, infoHash: String): File = File(folder(context), infoHash + METADATA_SUFFIX)

    private fun resumeFile(context: Context, id: Int): File = File(folder(context), "$id$RESUME_SUFFIX")

    private fun stateFile(context: Context): File = File(context.noBackupFilesDir, "torrent_session")

    fun readMetadata(context: Context, infoHash: String): TorrentMetadata? =
        read(metadataFile(context, infoHash))?.let { TorrentMetadata.parse(it) }

    fun writeMetadata(context: Context, metadata: TorrentMetadata) =
        write(metadataFile(context, metadata.infoHash), metadata.bytes)

    fun readResume(context: Context, id: Int): ByteArray? = read(resumeFile(context, id))

    fun writeResume(context: Context, id: Int, bytes: ByteArray) = write(resumeFile(context, id), bytes)

    fun deleteResume(context: Context, id: Int) = AtomicFile(resumeFile(context, id)).delete()

    fun readState(context: Context): ByteArray? = read(stateFile(context))

    fun writeState(context: Context, bytes: ByteArray) = write(stateFile(context), bytes)

    fun sweep(context: Context, infoHashes: Set<String>, ids: Set<Int>, before: Long) {
        val kept = infoHashes.map { it + METADATA_SUFFIX } + ids.map { "$it$RESUME_SUFFIX" }
        folder(context).listFiles()
            ?.filter { file -> file.lastModified() < before && kept.none { file.name.startsWith(it) } }
            ?.forEach { it.delete() }
    }

    private fun read(file: File): ByteArray? = try {
        AtomicFile(file).readFully()
    } catch (_: IOException) {
        null
    }

    private fun write(file: File, bytes: ByteArray) {
        val target = AtomicFile(file)
        val stream = target.startWrite()
        try {
            stream.write(bytes)
            target.finishWrite(stream)
        } catch (e: IOException) {
            target.failWrite(stream)
            throw e
        }
    }
}
