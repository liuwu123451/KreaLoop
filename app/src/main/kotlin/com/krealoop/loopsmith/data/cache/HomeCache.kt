package com.krealoop.loopsmith.data.cache

import android.content.Context
import com.google.gson.Gson
import com.krealoop.loopsmith.data.model.HomeFeed
import com.krealoop.loopsmith.data.model.HomeLayout
import java.io.File

/** Disk cache for the home layout and each category feed. */
class HomeCache(context: Context) {

    private val gson = Gson()
    private val root = File(context.filesDir, "home_cache").apply { mkdirs() }

    fun readLayout(): HomeLayout? = read(LAYOUT_FILE, HomeLayout::class.java)

    fun writeLayout(layout: HomeLayout) {
        write(LAYOUT_FILE, layout)
    }

    fun readFeed(categoryType: Long): HomeFeed? =
        read(feedFile(categoryType), HomeFeed::class.java)

    fun writeFeed(categoryType: Long, feed: HomeFeed) {
        write(feedFile(categoryType), feed)
    }

    /** Remove every cached layout and feed. Logout clears the category lists only. */
    fun clear() {
        root.listFiles()?.forEach { it.delete() }
    }

    /** Drop category lists only. Layout is left in place until a new one is saved. */
    fun clearFeeds() {
        root.listFiles()?.forEach { file ->
            if (file.name.startsWith("feed_") && file.name.endsWith(".json")) file.delete()
        }
    }

    private fun feedFile(categoryType: Long) = "feed_$categoryType.json"

    private fun <T> read(name: String, type: Class<T>): T? {
        val file = File(root, name)
        if (!file.exists()) return null
        return runCatching {
            file.bufferedReader(Charsets.UTF_8).use { gson.fromJson(it, type) }
        }.getOrNull()
    }

    private fun write(name: String, value: Any) {
        runCatching {
            val temp = File(root, "$name.tmp")
            temp.bufferedWriter(Charsets.UTF_8).use { gson.toJson(value, it) }
            val target = File(root, name)
            if (!temp.renameTo(target)) {
                target.writeText(temp.readText())
                temp.delete()
            }
        }
    }

    private companion object {
        const val LAYOUT_FILE = "layout.json"
    }
}
