package com.moviebox.android.data

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class SourceRef(val provider: String, val value: String)
data class MovieItem(val title: String, val mediaType: String, val year: String?, val posterUrl: String?, val sources: List<SourceRef>)
data class AudioOption(val subjectId: String, val language: String, val label: String)
data class MediaDetails(val title: String, val mediaType: String, val year: String?, val description: String?, val posterUrl: String?, val seasons: List<Season> = emptyList(), val dubs: List<AudioOption> = emptyList())
data class Season(val number: Int, val episodes: List<Episode> = emptyList())
data class Episode(val season: Int, val number: Int, val title: String?)
data class Release(val index: Int, val filename: String, val quality: String?, val codec: String?, val language: String?, val sizeBytes: Long?, val sources: List<String> = emptyList())

class MovieBoxApi {
    // Production API from the MovieBox web project. Override with BuildConfig/local config for forks.
    private val base = "https://moviebox-tui-web-chi.vercel.app"
    private val client = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(45, TimeUnit.SECONDS).build()
    private val gson = Gson()
    private fun get(path: String): JsonObject {
        val request = Request.Builder().url(base + path).header("Accept", "application/json").build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) error(runCatching { gson.fromJson(body, JsonObject::class.java).get("message")?.asString }.getOrNull() ?: "MovieBox request failed (${response.code})")
            return gson.fromJson(body, JsonObject::class.java)
        }
    }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    fun search(query: String): List<MovieItem> {
        val root = get("/api/search?q=${enc(query)}")
        val arr = root.getAsJsonArray("results") ?: return emptyList()
        val type = object : TypeToken<List<SourceRef>>() {}.type
        return arr.map { e ->
            val o = e.asJsonObject
            MovieItem(o.str("title"), o.str("media_type", "movie"), o.optStr("year"), o.optStr("poster_url"), gson.fromJson(o.get("sources"), type) ?: emptyList())
        }
    }
    fun details(source: SourceRef): MediaDetails {
        val root = get("/api/details?provider=${enc(source.provider)}&id=${enc(source.value)}")
        val seasons = root.getAsJsonArray("seasons")?.map { se ->
            val s = se.asJsonObject
            val eps = s.getAsJsonArray("episodes")?.map { ep -> val e=ep.asJsonObject; Episode(e.int("season", s.int("number")), e.int("number"), e.optStr("title")) } ?: emptyList()
            Season(s.int("number"), eps)
        } ?: emptyList()
        val dubs = root.getAsJsonArray("dubs")?.map { item ->
            val dub = item.asJsonObject
            AudioOption(dub.str("subject_id", source.value), dub.str("language", "Original"), dub.str("label", dub.str("language", "Original")))
        } ?: emptyList()
        return MediaDetails(root.str("title"), root.str("media_type", "movie"), root.optStr("year"), root.optStr("description"), root.optStr("poster_url"), seasons, dubs)
    }
    fun releases(source: SourceRef, season: Int, episode: Int): List<Release> {
        val root = get("/api/streams?provider=${enc(source.provider)}&id=${enc(source.value)}&season=$season&episode=$episode")
        val arr = root.getAsJsonArray("streams") ?: return emptyList()
        return arr.map { e -> val o=e.asJsonObject; Release(o.int("index"), o.str("filename"), o.optStr("quality"), o.optStr("codec"), o.optStr("language"), o.get("size_bytes")?.takeUnless { it.isJsonNull }?.asLong, o.getAsJsonArray("sources")?.map { it.asString } ?: emptyList()) }
    }
    fun streamUrl(source: SourceRef, release: Release, season: Int, episode: Int): String =
        "$base/api/stream?provider=${enc(source.provider)}&id=${enc(source.value)}&index=${release.index}&season=$season&episode=$episode"
}
private fun JsonObject.str(k: String, fallback: String = "") = get(k)?.takeUnless { it.isJsonNull }?.asString ?: fallback
private fun JsonObject.optStr(k: String) = get(k)?.takeUnless { it.isJsonNull }?.asString
private fun JsonObject.int(k: String, fallback: Int = 0) = get(k)?.takeUnless { it.isJsonNull }?.asInt ?: fallback
