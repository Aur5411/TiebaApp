package com.huanchengfly.tieba.post.utils

import android.content.Context
import android.util.Log
import com.github.panpf.sketch.cache.DiskCache
import com.github.panpf.sketch.cache.internal.LruDiskCache
import java.io.File

object SketchCacheUtil {
    private const val TAG = "SketchCacheUtil"
    private const val DIR_NAME = "sketch3"

    fun internalRoot(context: Context): File =
        File(context.cacheDir, DIR_NAME).apply { mkdirs() }

    fun downloadCache(context: Context): DiskCache {
        val dir = File(internalRoot(context), "download")
        return ResilientDiskCache(
            LruDiskCache.ForDownloadBuilder(context).directory(dir).build(),
            "download",
            dir
        )
    }

    fun resultCache(context: Context): DiskCache {
        val dir = File(internalRoot(context), "result")
        return ResilientDiskCache(
            LruDiskCache.ForResultBuilder(context).directory(dir).build(),
            "result",
            dir
        )
    }

    fun legacyExternalRoot(context: Context): File? = try {
        context.externalCacheDir?.let { File(it, DIR_NAME) }
    } catch (e: Throwable) {
        null
    }

    fun isWritable(dir: File): Boolean {
        if (!dir.isDirectory) return false
        return try {
            val probe = File(dir, ".write_probe_${System.nanoTime()}")
            if (probe.createNewFile()) {
                probe.delete()
                true
            } else {
                false
            }
        } catch (e: Throwable) {
            false
        }
    }

    fun cleanupLegacyExternal(context: Context): Boolean {
        val legacy = legacyExternalRoot(context) ?: return true
        if (!legacy.exists()) return true
        if (isWritable(legacy)) {
            return try {
                val deleted = legacy.deleteRecursively()
                if (!deleted) {
                    Log.w(TAG, "failed to delete legacy sketch cache: ${legacy.path}")
                }
                deleted
            } catch (e: Throwable) {
                Log.w(TAG, "failed to delete legacy sketch cache: ${legacy.path}", e)
                false
            }
        }
        val parent = legacy.parentFile
        if (parent == null || !parent.isDirectory) {
            Log.w(TAG, "legacy sketch cache parent missing: ${legacy.path}")
            return false
        }
        val quarantine = File(parent, "$DIR_NAME.broken.${System.currentTimeMillis()}")
        val renamed = try {
            legacy.renameTo(quarantine)
        } catch (e: Throwable) {
            Log.w(TAG, "failed to rename legacy sketch cache: ${legacy.path}", e)
            false
        }
        if (!renamed) {
            Log.w(
                TAG,
                "legacy sketch cache is not writable and cannot be renamed: ${legacy.path}"
            )
            return false
        }
        return try {
            quarantine.deleteRecursively()
        } catch (e: Throwable) {
            Log.w(TAG, "failed to delete quarantined sketch cache: ${quarantine.path}", e)
            false
        }
    }
}
