package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.domain.stories.StoriesCatalog
import com.example.domain.stories.StoryCategory
import com.example.domain.stories.StoryItem
import com.example.domain.stories.StoryVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class StoriesRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val cacheMutex = Mutex()

    @Volatile
    private var cachedCatalog: StoriesCatalog? = null

    suspend fun loadCatalog(): StoriesCatalog? = cacheMutex.withLock {
        cachedCatalog?.let { return@withLock it }
        withContext(Dispatchers.IO) {
            runCatching {
                val rawJson = appContext.assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                }
                parseCatalogJson(rawJson)
            }.onSuccess { parsed ->
                if (parsed.items.isNotEmpty()) {
                    cachedCatalog = parsed
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to load stories catalog from $ASSET_PATH", err)
            }.getOrNull()?.takeIf { it.items.isNotEmpty() }
        }
    }

    internal fun parseCatalogJson(rawJson: String): StoriesCatalog {
        val root = JSONObject(rawJson)
        val categories = buildList {
            val arr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until arr.length()) {
                runCatching {
                    val obj = arr.optJSONObject(i) ?: return@runCatching
                    add(
                        StoryCategory(
                            id = obj.optCleanString("id"),
                            name = obj.optCleanString("name"),
                            description = obj.optCleanString("description"),
                        ),
                    )
                }
            }
        }

        val items = buildList {
            val arr = root.optJSONArray("items") ?: JSONArray()
            for (i in 0 until arr.length()) {
                runCatching {
                    val obj = arr.optJSONObject(i) ?: return@runCatching
                    val id = obj.optCleanString("id")
                    if (id.isEmpty()) return@runCatching
                    val videoObj = obj.optJSONObject("video")
                    val videoUrl = videoObj?.optCleanStringOrNull("url")
                    val videoTitle = videoObj?.optCleanStringOrNull("title")
                    val group = obj.optCleanStringOrNull("group")
                    val death = obj.optCleanStringOrNull("death")

                    add(
                        StoryItem(
                            id = id,
                            category = obj.optCleanString("category"),
                            order = obj.optInt("order", i + 1),
                            group = group,
                            name = obj.optCleanString("name"),
                            title = obj.optCleanString("title"),
                            summary = obj.optCleanString("summary"),
                            paragraphs = obj.optJSONArray("paragraphs").toNonBlankStringList(),
                            quranSurahs = obj.optJSONArray("quran").toNonBlankStringList(),
                            ayahs = obj.optJSONArray("ayahs").toNonBlankStringList(),
                            hadith = obj.optJSONArray("hadith").toNonBlankStringList(),
                            sira = obj.optJSONArray("sira").toNonBlankStringList(),
                            lessons = obj.optJSONArray("lessons").toNonBlankStringList(),
                            death = death,
                            video = videoUrl?.let { StoryVideo(url = it, title = videoTitle) },
                        ),
                    )
                }
            }
        }

        return StoriesCatalog(
            name = root.optCleanString("name"),
            description = root.optCleanString("description"),
            categories = categories,
            items = items,
        )
    }

    private fun JSONObject.optCleanString(key: String): String {
        if (isNull(key)) return ""
        val value = optString(key, "").trim()
        return if (value.equals("null", ignoreCase = true)) "" else value
    }

    private fun JSONObject.optCleanStringOrNull(key: String): String? {
        return optCleanString(key).takeIf { it.isNotEmpty() }
    }

    private fun JSONArray?.toNonBlankStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                runCatching {
                    if (!isNull(i)) {
                        val value = optString(i, "").trim()
                        if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                            add(value)
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "StoriesRepository"
        const val ASSET_PATH = "hoda_stories.json"
    }
}
