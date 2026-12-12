package com.huanchengfly.tieba.post.utils

import android.util.Log
import com.github.panpf.sketch.cache.DiskCache
import com.github.panpf.sketch.util.Logger
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.sync.Mutex

class ResilientDiskCache(
    private val delegate: DiskCache,
    private val name: String,

    private val fallbackDirectory: File,
) : DiskCache {

    private companion object {
        const val TAG = "ResilientDiskCache"
    }

    private val degraded = AtomicBoolean(false)
    private val fallbackLocks = ConcurrentHashMap<String, Mutex>()

    val isDegraded: Boolean
        get() = degraded.get()

    private fun warn(action: String, e: Throwable, degrade: Boolean = true) {

        if (degrade) degraded.set(true)
        try {
            Log.w(TAG, "$name disk cache $action failed, degraded to memory only", e)
        } catch (t: Throwable) {

        }
    }

    private inline fun <T> skipWhenDegraded(fallback: T, block: () -> T): T =
        if (degraded.get()) fallback else block()

    override var logger: Logger?
        get() = delegate.logger
        set(value) {
            delegate.logger = value
        }

    override val directory: File
        get() = skipWhenDegraded(fallbackDirectory) {
            try {
                delegate.directory
            } catch (e: Throwable) {
                warn("directory", e)
                fallbackDirectory
            }
        }

    override val maxSize: Long
        get() = try {
            delegate.maxSize
        } catch (e: Throwable) {
            0L
        }

    override val size: Long
        get() = skipWhenDegraded(0L) {
            try {
                delegate.size
            } catch (e: Throwable) {
                warn("size", e)
                0L
            }
        }

    override fun edit(key: String): DiskCache.Editor? = skipWhenDegraded(null) {
        try {
            delegate.edit(key)
        } catch (e: Throwable) {
            warn("edit", e)
            null
        }
    }

    override fun remove(key: String): Boolean = skipWhenDegraded(false) {
        try {
            delegate.remove(key)
        } catch (e: Throwable) {
            warn("remove", e)
            false
        }
    }

    override fun get(key: String): DiskCache.Snapshot? = skipWhenDegraded(null) {
        try {
            delegate[key]
        } catch (e: Throwable) {
            warn("get", e)
            null
        }
    }

    override fun exist(key: String): Boolean = skipWhenDegraded(false) {
        try {
            delegate.exist(key)
        } catch (e: Throwable) {
            warn("exist", e)
            false
        }
    }

    override fun clear() {
        try {
            delegate.clear()
        } catch (e: Throwable) {
            warn("clear", e)
        }

        degraded.set(false)
    }

    override fun editLock(key: String): Mutex {
        val fallback = fallbackLocks.getOrPut(key) { Mutex() }
        if (degraded.get()) return fallback
        val lock = try {
            delegate.editLock(key)
        } catch (e: Throwable) {
            warn("editLock", e)
            null
        }
        return lock ?: fallback
    }

    override fun close() {
        try {
            delegate.close()
        } catch (e: Throwable) {
            warn("close", e, degrade = false)
        }
    }
}
