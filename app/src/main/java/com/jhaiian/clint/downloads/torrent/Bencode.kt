package com.jhaiian.clint.downloads.torrent

import java.io.ByteArrayOutputStream

internal object Bencode {

    fun encode(value: Any): ByteArray = ByteArrayOutputStream().also { write(it, value) }.toByteArray()

    private fun write(out: ByteArrayOutputStream, value: Any?) {
        when (value) {
            is ByteArray -> writeBytes(out, value)
            is String -> writeBytes(out, value.toByteArray())
            is Number -> out.write("i${value.toLong()}e".toByteArray())
            is List<*> -> {
                out.write('l'.code)
                value.forEach { write(out, it) }
                out.write('e'.code)
            }
            is Map<*, *> -> {
                out.write('d'.code)
                value.entries.sortedBy { it.key.toString() }.forEach { (key, entry) ->
                    write(out, key)
                    write(out, entry)
                }
                out.write('e'.code)
            }
            else -> throw IllegalArgumentException("Cannot encode $value")
        }
    }

    private fun writeBytes(out: ByteArrayOutputStream, bytes: ByteArray) {
        out.write("${bytes.size}:".toByteArray())
        out.write(bytes)
    }
}
