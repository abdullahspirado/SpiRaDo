package com.example.data.repository

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import android.util.Log
import com.example.domain.tafsir.AyahTafsirEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.InputStreamReader

/**
 * Low-memory streaming repository for `assets/hoda_tafsir.json` (~12 MB).
 *
 * Uses [JsonReader] to stream the JSON file and caches **only one surah** at a time
 * (the currently opened surah) to avoid holding the entire dataset in RAM.
 * Fault-tolerant: if the asset is missing or malformed, returns `null` without crashing.
 */
class TafsirRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val cacheMutex = Mutex()

    @Volatile
    private var cachedSurahNumber: Int = -1

    @Volatile
    private var cachedSurahEntries: Map<Int, AyahTafsirEntry> = emptyMap()

    suspend fun getAyahTafsir(surah: Int, ayah: Int): AyahTafsirEntry? {
        if (surah !in 1..114 || ayah < 1) return null
        val surahMap = loadSurahMap(surah) ?: return null
        return surahMap[ayah]
    }

    private suspend fun loadSurahMap(targetSurah: Int): Map<Int, AyahTafsirEntry>? = cacheMutex.withLock {
        if (cachedSurahNumber == targetSurah && cachedSurahEntries.isNotEmpty()) {
            return@withLock cachedSurahEntries
        }
        withContext(Dispatchers.IO) {
            runCatching {
                streamSurahFromAsset(targetSurah)
            }.onSuccess { parsed ->
                if (parsed.isNotEmpty()) {
                    cachedSurahNumber = targetSurah
                    cachedSurahEntries = parsed
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to stream tafsir for surah $targetSurah from $ASSET_PATH", err)
            }.getOrNull()?.takeIf { it.isNotEmpty() }
        }
    }

    private fun streamSurahFromAsset(targetSurah: Int): Map<Int, AyahTafsirEntry> {
        val result = HashMap<Int, AyahTafsirEntry>()
        appContext.assets.open(ASSET_PATH).use { inputStream ->
            JsonReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
                if (reader.peek() != JsonToken.BEGIN_OBJECT) return emptyMap()
                reader.beginObject()
                while (reader.hasNext()) {
                    val topName = reader.nextName()
                    if (topName == "items" && reader.peek() == JsonToken.BEGIN_ARRAY) {
                        readItemsForSurah(reader, targetSurah, result)
                        // Stop scanning top-level keys once target surah has been collected
                        break
                    } else {
                        reader.skipValue()
                    }
                }
            }
        }
        return result
    }

    private fun readItemsForSurah(
        reader: JsonReader,
        targetSurah: Int,
        outMap: MutableMap<Int, AyahTafsirEntry>,
    ) {
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                reader.skipValue()
                continue
            }
            reader.beginObject()
            var surah = -1
            var ayah = -1
            var tafsirText = ""
            var words: List<Pair<String, String>> = emptyList()
            var skipRest = false

            while (reader.hasNext()) {
                val field = reader.nextName()
                if (skipRest) {
                    reader.skipValue()
                    continue
                }
                when (field) {
                    "s" -> {
                        surah = if (reader.peek() == JsonToken.NUMBER) reader.nextInt() else {
                            reader.skipValue(); -1
                        }
                        if (surah != targetSurah) {
                            skipRest = true
                        }
                    }
                    "a" -> {
                        ayah = if (reader.peek() == JsonToken.NUMBER) reader.nextInt() else {
                            reader.skipValue(); -1
                        }
                    }
                    "t" -> {
                        tafsirText = if (reader.peek() == JsonToken.STRING) reader.nextString() else {
                            reader.skipValue(); ""
                        }
                    }
                    "w" -> {
                        words = if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                            readWordMeanings(reader)
                        } else {
                            reader.skipValue(); emptyList()
                        }
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()

            if (surah == targetSurah && ayah >= 1) {
                outMap[ayah] = AyahTafsirEntry(
                    surah = surah,
                    ayah = ayah,
                    tafsirText = tafsirText,
                    words = words,
                )
            } else if (surah > targetSurah && outMap.isNotEmpty()) {
                // Items are sorted by surah; stop early once we pass targetSurah
                break
            }
        }
    }

    private fun readWordMeanings(reader: JsonReader): List<Pair<String, String>> {
        val list = ArrayList<Pair<String, String>>()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonToken.BEGIN_ARRAY) {
                reader.skipValue()
                continue
            }
            reader.beginArray()
            val word = if (reader.hasNext() && reader.peek() == JsonToken.STRING) {
                reader.nextString()
            } else {
                if (reader.hasNext()) reader.skipValue()
                ""
            }
            val meaning = if (reader.hasNext() && reader.peek() == JsonToken.STRING) {
                reader.nextString()
            } else {
                if (reader.hasNext()) reader.skipValue()
                ""
            }
            while (reader.hasNext()) {
                reader.skipValue()
            }
            reader.endArray()
            if (word.isNotBlank() || meaning.isNotBlank()) {
                list.add(word to meaning)
            }
        }
        reader.endArray()
        return list
    }

    companion object {
        private const val TAG = "TafsirRepository"
        const val ASSET_PATH = "hoda_tafsir.json"
    }
}
