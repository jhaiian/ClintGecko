package com.jhaiian.clint.downloads

import com.jhaiian.clint.util.ignoreErrors
import java.io.Closeable
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

internal class DownloadFileWriter(
    private val channel: FileChannel,
    private val chunkBytes: Int,
    private val stalledMessage: String
) : Closeable {

    private class Chunk(val position: Long, val buffer: ByteArray, val count: Int)

    private val queue = LinkedBlockingQueue<Chunk>()
    private val spare = ConcurrentLinkedQueue<ByteArray>()
    private val room = Semaphore(MAX_QUEUED_BYTES)
    private val enqueued = AtomicLong(0L)
    private val written = AtomicLong(0L)
    private val drainLock = ReentrantLock()
    private val drained = drainLock.newCondition()
    private var completed = 0L
    @Volatile private var closed = false

    @Volatile
    var failure: IOException? = null
        private set

    val writtenBytes: Long get() = written.get()

    val hasPending: Boolean get() = room.availablePermits() < MAX_QUEUED_BYTES

    private val thread = Thread(::drain, "clint-download-writer").apply {
        isDaemon = true
        start()
    }

    fun write(position: Long, source: ByteArray, offset: Int, count: Int) {
        failure?.let { throw it }
        if (closed) throw IOException("Download file is already closed")
        if (count <= 0) return
        if (!room.tryAcquire(count, STALL_NANOS, TimeUnit.NANOSECONDS)) throw stalled()
        val buffer = spare.poll()?.takeIf { it.size >= count } ?: ByteArray(maxOf(count, chunkBytes))
        System.arraycopy(source, offset, buffer, 0, count)
        enqueued.incrementAndGet()
        queue.put(Chunk(position, buffer, count))
    }

    fun awaitQueued() {
        val target = enqueued.get()
        drainLock.withLock {
            var seen = completed
            var waitNanos = STALL_NANOS
            while (completed < target) {
                waitNanos = drained.awaitNanos(waitNanos)
                if (completed != seen) {
                    seen = completed
                    waitNanos = STALL_NANOS
                } else if (waitNanos <= 0L) {
                    stalled()
                    return
                }
            }
        }
    }

    private fun stalled(): IOException = failure ?: IOException(stalledMessage).also { failure = it }

    fun flush() {
        awaitQueued()
        failure?.let { throw it }
    }

    private fun drain() {
        while (true) {
            val chunk = queue.take()
            if (chunk === STOP) return
            if (failure == null) {
                try {
                    val bytes = ByteBuffer.wrap(chunk.buffer, 0, chunk.count)
                    var position = chunk.position
                    while (bytes.hasRemaining()) position += channel.write(bytes, position)
                    written.addAndGet(chunk.count.toLong())
                } catch (e: IOException) {
                    failure = e
                }
            }
            if (chunk.buffer.size == chunkBytes) spare.offer(chunk.buffer)
            room.release(chunk.count)
            drainLock.withLock {
                completed++
                drained.signalAll()
            }
        }
    }

    fun finish(): IOException? = try {
        close()
        null
    } catch (e: IOException) {
        e
    }

    override fun close() {
        if (closed) return
        closed = true
        try {
            flush()
            ignoreErrors { channel.force(false) }
        } finally {
            queue.put(STOP)
            thread.join(JOIN_TIMEOUT_MS)
            channel.close()
        }
    }

    private companion object {
        const val MAX_QUEUED_BYTES = 16 * 1024 * 1024
        const val JOIN_TIMEOUT_MS = 5000L
        val STALL_NANOS = TimeUnit.SECONDS.toNanos(60L)
        private val STOP = Chunk(-1L, ByteArray(0), 0)
    }
}
