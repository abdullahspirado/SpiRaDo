package com.example.domain.ruqyah

data class RuqyahReadSpec(
    val id: String,
    val titleAr: String,
    val categoryAr: String,
    val sourceAr: String,
    val defaultRepeats: Int,
    val surahNumber: Int? = null,
    val ayahStart: Int? = null,
    val ayahEnd: Int? = null,
    val fallbackTextAr: String = "",
)

data class RuqyahReadItem(
    val id: String,
    val titleAr: String,
    val categoryAr: String,
    val textAr: String,
    val defaultRepeats: Int,
    val sourceAr: String,
)

data class RuqyahAudioTrack(
    val id: String,
    val titleAr: String,
    val fileName: String,
    val reciterId: String,
    val reciterNameAr: String,
) {
    val assetPath: String
        get() = "ruqyah/$fileName"
}

data class RuqyahReciter(
    val id: String,
    val nameAr: String,
    val tracks: List<RuqyahAudioTrack>,
)

data class RuqyahCatalogState(
    val isLoading: Boolean = false,
    val reciters: List<RuqyahReciter> = emptyList(),
    val missingFilesMessageAr: String? = null,
) {
    val hasPlayableTracks: Boolean
        get() = reciters.any { it.tracks.isNotEmpty() }
}
