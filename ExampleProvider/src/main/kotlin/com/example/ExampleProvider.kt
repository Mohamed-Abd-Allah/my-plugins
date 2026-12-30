package com.example

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*

class ExampleProvider : MainAPI() {
    override var name = "Internet Archive"
    override var mainUrl = "https://archive.org"
    override var lang = "en"
    override val supportedTypes = setOf(TvType.Movie)

    data class Doc(val identifier: String, val title: String?)
    data class Body(val docs: List<Doc>)
    data class Search(val response: Body)
    data class AFile(val name: String)
    data class Meta(val files: List<AFile>)

    override suspend fun search(query: String): List<SearchResponse> {
        val res = app.get(
            "$mainUrl/advancedsearch.php",
            params = mapOf(
                "q" to "($query) AND collection:feature_films",
                "fl[]" to "identifier,title",
                "rows" to "30",
                "output" to "json"
            )
        ).parsedSafe<Search>() ?: return emptyList()

        return res.response.docs.map {
            newMovieSearchResponse(
                it.title ?: it.identifier,
                "$mainUrl/details/${it.identifier}",
                TvType.Movie
            ) { posterUrl = "$mainUrl/services/img/${it.identifier}" }
        }
    }

    override suspend fun load(url: String): LoadResponse {
        val id = url.substringAfterLast("/")
        return newMovieLoadResponse(id, url, TvType.Movie, id) {
            posterUrl = "$mainUrl/services/img/$id"
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val meta = app.get("$mainUrl/metadata/$data")
            .parsedSafe<Meta>() ?: return false
        val videos = meta.files.filter { it.name.endsWith(".mp4") }
        videos.forEach {
            val link = "$mainUrl/download/$data/" +
                android.net.Uri.encode(it.name, "/")
            callback(newExtractorLink(name, it.name, link))
        }
        return videos.isNotEmpty()
    }
}
