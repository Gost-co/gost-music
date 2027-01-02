package com.example.data.remote

import com.example.data.model.AudioSource
import com.example.data.model.LyricLine
import com.example.data.model.LyricsResult
import com.example.data.model.SourceHealth
import com.example.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class MultiSourceClient(cacheDir: File? = null) {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .apply {
            if (cacheDir != null) {
                cache(Cache(File(cacheDir, "http_audio_meta"), 20L * 1024L * 1024L))
            }
        }
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val noRedirectClient: OkHttpClient = httpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val appHeader = "GostMusic/1.1 (OpenSource Android Audio Client)"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val lrcRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")
    private val maxResponseBytes = 5L * 1024L * 1024L

    @Volatile
    private var cachedAudiusHost: String? = null

    private fun readBodyCapped(body: okhttp3.ResponseBody?): String? {
        if (body == null) return null
        val contentLength = body.contentLength()
        if (contentLength > maxResponseBytes) return null
        return body.byteStream().use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxResponseBytes) return null
                out.write(buf, 0, read)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }

    private fun getString(url: String, accept: String = "application/json", maxStaleSec: Int = 300): String? =
        getStringInternal(url, accept, "max-age=$maxStaleSec")

    /** Never-cached GET: for URLs that embed a secret (API key / token) in the query string. */
    private fun getUncachedString(url: String, accept: String = "application/json"): String? =
        getStringInternal(url, accept, "no-store")

    private fun getStringInternal(url: String, accept: String, cacheControl: String): String? {
        if (!UrlSafety.isSafeHttpsUrl(url)) return null
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", appHeader)
                .header("Accept", accept)
                .header("Cache-Control", cacheControl)
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                readBodyCapped(response.body)
            }
        }.getOrNull()
    }

    private fun resolveAudiusHost(): String {
        cachedAudiusHost?.let { return it }
        val body = getString("https://api.audius.co", maxStaleSec = 3600)
        if (body != null) {
            val parsed = runCatching {
                val arr = JSONObject(body).optJSONArray("data")
                arr?.optString(0)?.trimEnd('/')?.takeIf { UrlSafety.isPublicHttpsUrl(it) }
            }.getOrNull()
            if (parsed != null) {
                cachedAudiusHost = parsed
                return parsed
            }
        }
        return "https://discoveryprovider.audius.co"
    }

    suspend fun pingSource(sourceId: String): SourceHealth = withContext(Dispatchers.IO) {
        val url = when (sourceId) {
            "audius" -> "${resolveAudiusHost()}/v1/tracks/trending?app_name=gostmusic&limit=1"
            "deezer" -> "https://api.deezer.com/chart/0/tracks?limit=1"
            "radio_browser" -> "https://de1.api.radio-browser.info/json/stations/search?hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=1"
            "archive" -> "https://archive.org/advancedsearch.php?q=mediatype%3Aaudio&fl%5B%5D=identifier&rows=1&output=json"
            "itunes" -> "https://itunes.apple.com/search?term=synthwave&media=music&entity=song&limit=1"
            "youtube_music" -> "https://music.youtube.com/"
            "lrclib" -> "https://lrclib.net/api/search?q=daft+punk"
            else -> return@withContext SourceHealth(id = sourceId, latencyMs = 1L, isOnline = true)
        }
        val start = System.nanoTime()
        val ok = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", appHeader)
                .header("Cache-Control", "no-cache")
                .build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
        val elapsedMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        SourceHealth(id = sourceId, latencyMs = if (ok) elapsedMs else -1L, isOnline = ok)
    }

    suspend fun fetchAudiusTrending(limit: Int = 20): List<Track> = withContext(Dispatchers.IO) {
        val host = resolveAudiusHost()
        val body = getString("$host/v1/tracks/trending?app_name=gostmusic&limit=$limit", maxStaleSec = 600)
            ?: return@withContext emptyList()
        parseAudiusTracks(body, host)
    }

    suspend fun searchAudius(query: String, limit: Int = 20): List<Track> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val host = resolveAudiusHost()
        val body = getString("$host/v1/tracks/search?query=$encoded&app_name=gostmusic&limit=$limit", maxStaleSec = 600)
            ?: return@withContext emptyList()
        parseAudiusTracks(body, host)
    }

    private fun parseAudiusTracks(json: String, host: String): List<Track> = runCatching {
        val data = JSONObject(json).optJSONArray("data") ?: return emptyList()
        val results = ArrayList<Track>(data.length())
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
            val title = obj.textOrNull("title") ?: continue
            val user = obj.optJSONObject("user")
            val artist = user?.textOrNull("name") ?: "Independent Artist"
            val artObj = obj.optJSONObject("artwork")
            val rawArtwork = artObj?.optString("480x480")?.takeIf { it.isNotBlank() }
                ?: artObj?.optString("1000x1000")?.takeIf { it.isNotBlank() }
                ?: artObj?.optString("150x150")
                ?: ""
            val artwork = rawArtwork.takeIf { UrlSafety.isSafeHttpsUrl(it) }.orEmpty()
            val durationSec = obj.optLong("duration", 0L)
            val genre = obj.optString("genre", "Electronic")
            val permalink = obj.optString("permalink", "").takeIf {
                it.startsWith("/") && !it.contains("..") && !it.contains('\n') && !it.contains('\r')
            }.orEmpty()
            val safeId = URLEncoder.encode(id, "UTF-8")
            val streamUrl = "$host/v1/tracks/$safeId/stream?app_name=gostmusic"
            results.add(
                Track(
                    id = "audius_$id",
                    title = title,
                    artist = artist,
                    album = obj.optString("mood", genre).ifBlank { "Audius Open" },
                    artworkUrl = artwork,
                    streamUrl = streamUrl,
                    durationMs = durationSec * 1000L,
                    source = AudioSource.AUDIUS,
                    codec = "MP3",
                    bitrateKbps = 320,
                    genre = genre,
                    externalUrl = if (permalink.isNotBlank()) "https://audius.co$permalink" else "",
                )
            )
        }
        results
    }.getOrDefault(emptyList())

    suspend fun fetchItunesTrending(limit: Int = 20): List<Track> = withContext(Dispatchers.IO) {
        val body = getString("https://itunes.apple.com/us/rss/topsongs/limit=$limit/json", maxStaleSec = 900)
            ?: return@withContext emptyList()
        val queries = runCatching {
            val entries = JSONObject(body).optJSONObject("feed")?.optJSONArray("entry") ?: return@runCatching emptyList()
            val list = ArrayList<String>(minOf(entries.length(), 8))
            for (i in 0 until minOf(entries.length(), 8)) {
                val entry = entries.optJSONObject(i) ?: continue
                val title = entry.optJSONObject("im:name")?.optString("label").orEmpty()
                val artist = entry.optJSONObject("im:artist")?.optString("label").orEmpty()
                if (title.isNotBlank()) list.add("$artist $title".trim())
            }
            list
        }.getOrDefault(emptyList())

        if (queries.isEmpty()) return@withContext searchItunes("top hits", limit)

        // Parallel resolution cuts cold-start latency drastically vs sequential loop
        val parallelHits = coroutineScope {
            queries.map { q ->
                async { searchItunes(q, 1).firstOrNull() }
            }.awaitAll().filterNotNull()
        }
        val combined = LinkedHashMap<String, Track>(limit)
        parallelHits.forEach { combined.putIfAbsent(it.id, it) }
        if (combined.size < 12) {
            searchItunes("rock electronic", limit).forEach { combined.putIfAbsent(it.id, it) }
        }
        combined.values.toList()
    }

    suspend fun searchItunes(query: String, limit: Int = 25): List<Track> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val body = getString("https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=$limit", maxStaleSec = 600)
            ?: return@withContext emptyList()
        runCatching {
            val arr = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
            val list = ArrayList<Track>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val preview = obj.optString("previewUrl").takeIf { it.startsWith("https://") } ?: continue
                val trackId = obj.optLong("trackId", 0L)
                if (trackId == 0L) continue
                val art100 = obj.optString("artworkUrl100", "")
                val art600 = art100.replace("100x100bb", "600x600bb")
                    .takeIf { UrlSafety.isSafeHttpsUrl(it) }.orEmpty()
                val viewUrl = obj.optString("trackViewUrl", "")
                    .takeIf { UrlSafety.isSafeHttpsUrl(it) }.orEmpty()
                list.add(
                    Track(
                        id = "itunes_$trackId",
                        title = obj.textOrNull("trackName") ?: "Unknown Track",
                        artist = obj.textOrNull("artistName") ?: "Unknown Artist",
                        album = obj.textOrNull("collectionName").orEmpty(),
                        artworkUrl = art600,
                        streamUrl = preview,
                        durationMs = obj.optLong("trackTimeMillis", 30_000L),
                        source = AudioSource.ITUNES,
                        codec = "AAC",
                        bitrateKbps = 256,
                        genre = obj.optString("primaryGenreName", ""),
                        externalUrl = viewUrl,
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    /**
     * Radio Browser (github.com/segler-alex/radiobrowser-api-rust):
     * Zero-API-key community directory of live internet radio audio streams.
     * Strictly accepts HTTPS streams and HTTPS artwork to preserve usesCleartextTraffic=false.
     */
    suspend fun fetchRadioTopStations(limit: Int = 14): List<Track> = withContext(Dispatchers.IO) {
        val url = "https://de1.api.radio-browser.info/json/stations/search" +
            "?hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=${(limit * 2).coerceAtMost(40)}"
        val body = getString(url, maxStaleSec = 900) ?: return@withContext emptyList()
        parseRadioBrowserStations(body, limit)
    }

    suspend fun searchRadioStations(query: String, limit: Int = 14): List<Track> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://de1.api.radio-browser.info/json/stations/search" +
            "?name=$encoded&hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=${(limit * 2).coerceAtMost(40)}"
        val byName = getString(url, maxStaleSec = 600)?.let { parseRadioBrowserStations(it, limit) }.orEmpty()
        if (byName.size >= 4) return@withContext byName
        val tagUrl = "https://de1.api.radio-browser.info/json/stations/search" +
            "?tag=$encoded&hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=${(limit * 2).coerceAtMost(40)}"
        val byTag = getString(tagUrl, maxStaleSec = 600)?.let { parseRadioBrowserStations(it, limit) }.orEmpty()
        (byName + byTag).distinctBy { it.id }.take(limit)
    }

    private fun parseRadioBrowserStations(json: String, limit: Int): List<Track> = runCatching {
        val arr = JSONArray(json)
        val out = ArrayList<Track>(minOf(arr.length(), limit))
        val seenUrls = HashSet<String>()
        for (i in 0 until arr.length()) {
            if (out.size >= limit) break
            val obj = arr.optJSONObject(i) ?: continue
            val uuid = obj.optString("stationuuid").takeIf { it.isNotBlank() } ?: continue
            val rawName = obj.textOrNull("name")?.trim() ?: continue
            // Same validator the player uses: a bare startsWith("https://") would accept
            // https://127.0.0.1:8080/admin or https://localhost/ as a "radio stream".
            val resolved = obj.optString("url_resolved").trim()
                .takeIf { UrlSafety.isValidPublicHttpsSyntax(it) }
                ?: obj.optString("url").trim().takeIf { UrlSafety.isValidPublicHttpsSyntax(it) }
                ?: continue
            val lowerUrl = resolved.lowercase()
            // Avoid playlist wrappers (.m3u/.pls) that Android MediaPlayer cannot stream directly
            if (lowerUrl.endsWith(".m3u") || lowerUrl.endsWith(".m3u8") || lowerUrl.endsWith(".pls")) continue
            if (!seenUrls.add(resolved)) continue

            val codec = obj.optString("codec").trim().uppercase().take(6).ifBlank { "MP3" }
            val bitrate = obj.optInt("bitrate", 128).coerceAtLeast(0)
            val country = obj.optString("countrycode").trim().uppercase()
            val tags = obj.optString("tags").split(",").map { it.trim() }.filter { it.isNotBlank() }
            val genre = tags.firstOrNull()?.replaceFirstChar { it.uppercase() } ?: "Live Radio"
            val artistLabel = listOfNotNull(
                country.takeIf { it.isNotBlank() },
                genre.takeIf { it.isNotBlank() },
            ).joinToString(" • ").ifBlank { "Radio Browser" }
            val favicon = obj.optString("favicon").trim().takeIf { it.startsWith("https://") }.orEmpty()
            val homepage = obj.optString("homepage").trim().takeIf { it.startsWith("https://") }.orEmpty()

            out.add(
                Track(
                    id = "radio_$uuid",
                    title = rawName,
                    artist = artistLabel,
                    album = "Live Internet Radio",
                    artworkUrl = favicon,
                    streamUrl = resolved,
                    durationMs = 0L,
                    source = AudioSource.RADIO,
                    codec = codec,
                    bitrateKbps = bitrate,
                    genre = genre,
                    externalUrl = homepage,
                )
            )
        }
        out
    }.getOrDefault(emptyList())

    /**
     * Internet Archive Audio (github.com/internetarchive/dweb-archive / archive.org):
     * Zero-API-key open-access audio recordings resolved to direct HTTPS MP3/OGG/M4A streams.
     */
    suspend fun searchArchiveAudio(query: String, limit: Int = 8): List<Track> = withContext(Dispatchers.IO) {
        val clean = query.trim().takeIf { it.isNotBlank() } ?: return@withContext emptyList()
        // Archive.org's `q` is a Lucene query, not a search string: an unescaped quote/paren in a
        // track title breaks the query, and a crafted value could widen the search beyond audio.
        val luceneSafe = clean.replace(Regex("""[+\-!(){}\[\]^"~*?:\\/]|&&|\|\|"""), " ").trim()
        if (luceneSafe.isBlank()) return@withContext emptyList()
        val encodedQuery = URLEncoder.encode("mediatype:audio AND ($luceneSafe)", "UTF-8")
        val searchUrl = "https://archive.org/advancedsearch.php?q=$encodedQuery" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&sort[]=downloads+desc&rows=${limit.coerceIn(1, 10)}&output=json"
        val body = getString(searchUrl, maxStaleSec = 900) ?: return@withContext emptyList()

        val docs = runCatching {
            val arr = JSONObject(body).optJSONObject("response")?.optJSONArray("docs") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = UrlSafety.sanitizeArchiveIdentifier(o.optString("identifier")) ?: continue
                    val title = o.textOrNull("title")?.trim() ?: id
                    val creatorRaw = o.opt("creator")
                    val artist = when (creatorRaw) {
                        is JSONArray -> creatorRaw.optString(0).trim()
                        is String -> creatorRaw.trim()
                        else -> ""
                    }.ifBlank { "Internet Archive" }
                    add(Triple(id, title, artist))
                }
            }
        }.getOrDefault(emptyList())

        if (docs.isEmpty()) return@withContext emptyList()

        coroutineScope {
            docs.take(6).map { (identifier, itemTitle, itemArtist) ->
                async { resolveArchiveAudioTrack(identifier, itemTitle, itemArtist) }
            }.awaitAll().filterNotNull()
        }
    }

    private fun resolveArchiveAudioTrack(identifier: String, itemTitle: String, itemArtist: String): Track? {
        val metaBody = getString("https://archive.org/metadata/$identifier", maxStaleSec = 3600) ?: return null
        return runCatching {
            val files = JSONObject(metaBody).optJSONArray("files") ?: return null
            var bestName = ""
            var bestCodec = "MP3"
            var bestDurationMs = 0L
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.textOrNull("name")?.trim().orEmpty()
                val lower = name.lowercase()
                val codec = when {
                    lower.endsWith(".mp3") -> "MP3"
                    lower.endsWith(".m4a") -> "M4A"
                    lower.endsWith(".ogg") -> "OGG"
                    else -> continue
                }
                val isVbrMp3 = lower.endsWith(".mp3") && f.optString("format").contains("VBR", ignoreCase = true)
                val lengthSec = f.optString("length").substringBefore(".").toLongOrNull() ?: 0L
                val candidateDurMs = (lengthSec * 1000L).coerceAtLeast(0L)
                if (bestName.isBlank() || isVbrMp3) {
                    bestName = name
                    bestCodec = codec
                    bestDurationMs = candidateDurMs
                    if (isVbrMp3) break
                }
            }
            if (bestName.isBlank()) return null
            val segments = bestName.split("/")
            if (segments.any { it.isBlank() || it == "." || it == ".." || it.contains('\\') }) return null
            val encodedPath = segments.joinToString("/") { segment ->
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }
            val safeArchiveId = UrlSafety.sanitizeArchiveIdentifier(identifier) ?: return null
            val streamUrl = "https://archive.org/download/$safeArchiveId/$encodedPath"
            Track(
                id = "archive_$identifier",
                title = itemTitle,
                artist = itemArtist,
                album = "Internet Archive",
                artworkUrl = "https://archive.org/services/img/$safeArchiveId",
                streamUrl = streamUrl,
                durationMs = bestDurationMs,
                source = AudioSource.ARCHIVE,
                codec = bestCodec,
                bitrateKbps = 192,
                genre = "Open Archive",
                externalUrl = "https://archive.org/details/$safeArchiveId",
            )
        }.getOrNull()
    }

    /**
     * Deezer Public API (zero API key, zero OAuth):
     * Global charts, search catalog, artist top tracks, and public playlist/album metadata.
     */
    suspend fun fetchDeezerChart(limit: Int = 18): List<Track> = withContext(Dispatchers.IO) {
        val body = getString("https://api.deezer.com/chart/0/tracks?limit=${limit.coerceIn(1, 30)}", maxStaleSec = 900)
            ?: return@withContext emptyList()
        parseDeezerTracks(body)
    }

    suspend fun searchDeezer(query: String, limit: Int = 20): List<Track> = withContext(Dispatchers.IO) {
        val clean = query.trim().takeIf { it.isNotBlank() } ?: return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val body = getString("https://api.deezer.com/search?q=$encoded&limit=${limit.coerceIn(1, 30)}", maxStaleSec = 600)
            ?: return@withContext emptyList()
        parseDeezerTracks(body)
    }

    suspend fun fetchDeezerArtistTopTracks(artistName: String, limit: Int = 15): List<Track> = withContext(Dispatchers.IO) {
        val clean = artistName.trim().takeIf { it.isNotBlank() } ?: return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val searchBody = getString("https://api.deezer.com/search/artist?q=$encoded&limit=1", maxStaleSec = 900)
            ?: return@withContext emptyList()
        val artistId = runCatching {
            JSONObject(searchBody).optJSONArray("data")?.optJSONObject(0)?.optLong("id", 0L) ?: 0L
        }.getOrDefault(0L)
        if (artistId <= 0L) return@withContext searchDeezer(clean, limit)
        val topBody = getString("https://api.deezer.com/artist/$artistId/top?limit=${limit.coerceIn(1, 25)}", maxStaleSec = 900)
            ?: return@withContext searchDeezer(clean, limit)
        parseDeezerTracks(topBody)
    }

    suspend fun fetchDeezerPublicCollection(urlOrId: String): Pair<String, List<Pair<String, String>>> =
        withContext(Dispatchers.IO) {
            val regex = Regex("""deezer\.com/(?:[a-z]{2}/)?(playlist|album)/(\d+)""", RegexOption.IGNORE_CASE)
            val match = regex.find(urlOrId) ?: return@withContext "" to emptyList()
            val type = match.groupValues[1].lowercase()
            val id = match.groupValues[2]
            val body = getString("https://api.deezer.com/$type/$id", maxStaleSec = 300)
                ?: return@withContext "" to emptyList()
            runCatching {
                val root = JSONObject(body)
                val title = root.textOrNull("title") ?: "Deezer Import"
                val tracksArr = root.optJSONObject("tracks")?.optJSONArray("data") ?: JSONArray()
                val pairs = ArrayList<Pair<String, String>>(minOf(tracksArr.length(), 60))
                for (i in 0 until minOf(tracksArr.length(), 60)) {
                    val item = tracksArr.optJSONObject(i) ?: continue
                    val t = item.textOrNull("title")?.trim() ?: continue
                    val a = item.optJSONObject("artist")?.textOrNull("name")?.trim().orEmpty()
                    pairs.add(t to a)
                }
                title to pairs
            }.getOrDefault("" to emptyList())
        }

    private fun parseDeezerTracks(json: String): List<Track> = runCatching {
        val data = JSONObject(json).optJSONArray("data") ?: return emptyList()
        val list = ArrayList<Track>(data.length())
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optLong("id", 0L)
            if (id <= 0L) continue
            val preview = obj.optString("preview").trim().takeIf { UrlSafety.isSafeHttpsUrl(it) } ?: continue
            val title = obj.textOrNull("title")?.trim() ?: continue
            val artistObj = obj.optJSONObject("artist")
            val artist = artistObj?.textOrNull("name")?.trim() ?: "Unknown Artist"
            val albumObj = obj.optJSONObject("album")
            val album = albumObj?.textOrNull("title")?.trim().orEmpty()
            val artwork = albumObj?.optString("cover_big")?.takeIf { UrlSafety.isSafeHttpsUrl(it) }
                ?: albumObj?.optString("cover_medium")?.takeIf { UrlSafety.isSafeHttpsUrl(it) }
                ?: artistObj?.optString("picture_big")?.takeIf { UrlSafety.isSafeHttpsUrl(it) }
                .orEmpty()
            val durationSec = obj.optLong("duration", 30L).coerceAtLeast(0L)
            val link = obj.optString("link").trim().takeIf { UrlSafety.isSafeHttpsUrl(it) }.orEmpty()
            list.add(
                Track(
                    id = "deezer_$id",
                    title = title,
                    artist = artist,
                    album = album,
                    artworkUrl = artwork,
                    streamUrl = preview,
                    durationMs = durationSec * 1000L,
                    source = AudioSource.DEEZER,
                    codec = "MP3",
                    bitrateKbps = 128,
                    genre = "Global Chart",
                    externalUrl = link,
                )
            )
        }
        list
    }.getOrDefault(emptyList())

    /**
     * Spotube/Nuclear-inspired alternate audio source matcher:
     * searches Audius full-length streams, Deezer catalog, Internet Archive, and iTunes concurrently.
     */
    suspend fun findAlternateAudioSources(track: Track): List<Track> = coroutineScope {
        val q = "${track.artist} ${track.title}".trim()
        val audiusDef = async { searchAudius(q, 5) }
        val deezerDef = async { searchDeezer(q, 5) }
        val archiveDef = async { searchArchiveAudio(q, 3) }
        val itunesDef = async { searchItunes(q, 5) }
        (audiusDef.await() + deezerDef.await() + archiveDef.await() + itunesDef.await())
            .filterNot { it.id == track.id }
            .distinctBy { it.id }
    }

    suspend fun fetchLyrics(track: Track, forceRefresh: Boolean = false): LyricsResult = withContext(Dispatchers.IO) {
        val qTrack = URLEncoder.encode(track.title, "UTF-8")
        val qArtist = URLEncoder.encode(track.artist, "UTF-8")
        val cacheSec = if (forceRefresh) 0 else 86_400

        val exactBody = getString("https://lrclib.net/api/get?artist_name=$qArtist&track_name=$qTrack", maxStaleSec = cacheSec)
        if (exactBody != null) {
            val parsed = runCatching { parseLrclibObject(track.id, JSONObject(exactBody)) }.getOrNull()
            if (parsed != null) return@withContext parsed
        }

        val searchBody = getString("https://lrclib.net/api/search?q=$qArtist+$qTrack", maxStaleSec = cacheSec)
        if (searchBody != null) {
            val arr = runCatching { JSONArray(searchBody) }.getOrNull()
            if (arr != null && arr.length() > 0) {
                for (i in 0 until minOf(arr.length(), 4)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = parseLrclibObject(track.id, obj)
                    if (parsed != null && parsed.isSynced) return@withContext parsed
                }
                val first = arr.optJSONObject(0)?.let { parseLrclibObject(track.id, it) }
                if (first != null) return@withContext first
            }
        }

        LyricsResult(trackId = track.id, provider = "LRCLIB", isSynced = false)
    }

    private fun parseLrclibObject(trackId: String, obj: JSONObject): LyricsResult? {
        val synced = obj.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
        val plain = obj.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }

        if (synced != null) {
            val parsedLines = synced.lineSequence().mapNotNull { raw ->
                val match = lrcRegex.matchEntire(raw.trim()) ?: return@mapNotNull null
                val mins = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
                val secs = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val text = match.groupValues[4].trim()
                if (text.isBlank()) null
                else LyricLine(timeMs = mins * 60_000L + secs * 1_000L + millis, text = text)
            }.sortedBy { it.timeMs }.toList()

            if (parsedLines.isNotEmpty()) {
                return LyricsResult(
                    trackId = trackId,
                    provider = "LRCLIB Synced",
                    isSynced = true,
                    lines = parsedLines,
                    plainText = plain.orEmpty(),
                )
            }
        }

        if (plain != null) {
            return LyricsResult(
                trackId = trackId,
                provider = "LRCLIB Plain",
                isSynced = false,
                lines = plain.lineSequence().filter { it.isNotBlank() }.map { LyricLine(0L, it.trim()) }.toList(),
                plainText = plain,
            )
        }
        return null
    }

    /**
     * Fetches public Spotify playlist or album track metadata using Spotify's public embed page
     * (no OAuth or Premium required — Spotube-inspired metadata extraction).
     */
    suspend fun fetchSpotifyPublicPlaylist(urlOrId: String): Pair<String, List<Pair<String, String>>> =
        withContext(Dispatchers.IO) {
            val playlistRegex = Regex("""open\.spotify\.com/(playlist|album)/([A-Za-z0-9]+)""")
            val uriRegex = Regex("""spotify:(playlist|album):([A-Za-z0-9]+)""")
            val match = playlistRegex.find(urlOrId) ?: uriRegex.find(urlOrId)
            val type = match?.groupValues?.getOrNull(1) ?: "playlist"
            val id = match?.groupValues?.getOrNull(2)
                ?: urlOrId.trim().takeIf { it.matches(Regex("[A-Za-z0-9]{15,30}")) }
                ?: return@withContext "" to emptyList()

            val embedUrl = "https://open.spotify.com/embed/$type/$id"
            val html = getString(embedUrl, accept = "text/html,application/xhtml+xml", maxStaleSec = 120)
                ?: return@withContext "" to emptyList()

            val nextDataRegex = Regex("""<script id="__NEXT_DATA__" type="application/json">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            val rawJson = nextDataRegex.find(html)?.groupValues?.getOrNull(1)
                ?: return@withContext "" to emptyList()

            runCatching {
                val root = JSONObject(rawJson)
                val entity = root
                    .optJSONObject("props")
                    ?.optJSONObject("pageProps")
                    ?.optJSONObject("state")
                    ?.optJSONObject("data")
                    ?.optJSONObject("entity")
                    ?: return@runCatching "" to emptyList<Pair<String, String>>()

                val name = entity.textOrNull("name") ?: entity.textOrNull("title") ?: "Spotify Import"
                val trackList = entity.optJSONArray("trackList") ?: JSONArray()
                val tracks = ArrayList<Pair<String, String>>(trackList.length())
                for (i in 0 until trackList.length()) {
                    val item = trackList.optJSONObject(i) ?: continue
                    val title = item.textOrNull("title") ?: continue
                    val subtitle = item.optString("subtitle", "").replace('\u00A0', ' ').trim()
                    tracks.add(title to subtitle)
                }
                name to tracks
            }.getOrDefault("" to emptyList())
        }

    /**
     * Fetches public YouTube / YouTube Music playlist track metadata from ytInitialData
     * (zero API key, audio-only metadata — never loads video streams).
     */
    suspend fun fetchYouTubePublicPlaylist(urlOrId: String): Pair<String, List<Pair<String, String>>> =
        withContext(Dispatchers.IO) {
            val listParamRegex = Regex("""[?&]list=([A-Za-z0-9_-]+)""")
            val id = listParamRegex.find(urlOrId)?.groupValues?.getOrNull(1)
                ?: urlOrId.trim().takeIf { it.matches(Regex("[A-Za-z0-9_-]{12,64}")) }
                ?: return@withContext "" to emptyList()

            val playlistUrl = "https://www.youtube.com/playlist?list=$id"
            val html = runCatching {
                val req = Request.Builder()
                    .url(playlistUrl)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Cache-Control", "max-age=120")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null else readBodyCapped(resp.body)
                }
            }.getOrNull() ?: return@withContext "" to emptyList()

            val jsonRaw = Regex("""var ytInitialData\s*=\s*(\{.*?\});\s*</script>""", RegexOption.DOT_MATCHES_ALL)
                .find(html)?.groupValues?.getOrNull(1)
                ?: Regex("""ytInitialData\s*=\s*(\{.*?\});""", RegexOption.DOT_MATCHES_ALL)
                    .find(html)?.groupValues?.getOrNull(1)
                ?: return@withContext "" to emptyList()

            runCatching {
                val root = JSONObject(jsonRaw)
                val title = root.optJSONObject("metadata")
                    ?.optJSONObject("playlistMetadataRenderer")
                    ?.textOrNull("title")
                    ?: "YouTube Music Import"

                val pairs = ArrayList<Pair<String, String>>()
                val contents = root.optJSONObject("contents")
                    ?.optJSONObject("twoColumnBrowseResultsRenderer")
                    ?.optJSONArray("tabs")
                    ?.optJSONObject(0)
                    ?.optJSONObject("tabRenderer")
                    ?.optJSONObject("content")
                    ?.optJSONObject("sectionListRenderer")
                    ?.optJSONArray("contents")
                    ?.optJSONObject(0)
                    ?.optJSONObject("itemSectionRenderer")
                    ?.optJSONArray("contents")
                    ?.optJSONObject(0)
                    ?.optJSONObject("playlistVideoListRenderer")
                    ?.optJSONArray("contents")

                if (contents != null) {
                    for (i in 0 until minOf(contents.length(), 50)) {
                        val renderer = contents.optJSONObject(i)?.optJSONObject("playlistVideoRenderer") ?: continue
                        val rawTitle = renderer.optJSONObject("title")
                            ?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
                            ?.takeIf { it.isNotBlank() } ?: continue
                        val channel = renderer.optJSONObject("shortBylineText")
                            ?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
                            .orEmpty()
                            .replace(" - Topic", "", ignoreCase = true)
                            .trim()
                        val cleaned = rawTitle
                            .replace(Regex("""\s*\((?:Official|Lyrics|Audio|HD|4K|Music Video|Full Video)[^)]*\)""", RegexOption.IGNORE_CASE), "")
                            .replace(Regex("""\s*\[(?:Official|Lyrics|Audio|HD|4K|Music Video)[^\]]*\]""", RegexOption.IGNORE_CASE), "")
                            .trim()
                        pairs.add(cleaned.ifBlank { rawTitle } to channel)
                    }
                }
                title to pairs
            }.getOrDefault("" to emptyList())
        }

    /**
     * Nuclear-inspired stream prefetch: warms DNS/TLS + first bytes of the upcoming track
     * on Dispatchers.IO without decoding video or blocking the UI thread.
     */
    suspend fun prefetchStreamHeader(url: String) = withContext(Dispatchers.IO) {
        if (!UrlSafety.isPublicHttpsUrl(url)) return@withContext
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", appHeader)
                .header("Range", "bytes=0-1024")
                .build()
            noRedirectClient.newCall(req).execute().use { resp ->
                resp.body?.close()
            }
        }
    }

    suspend fun pingCustomEndpoint(rawUrl: String): SourceHealth = withContext(Dispatchers.IO) {
        val clean = rawUrl.trim()
        if (!UrlSafety.isPublicHttpsUrl(clean)) {
            return@withContext SourceHealth(id = "custom", latencyMs = -1L, isOnline = false)
        }
        val start = System.nanoTime()
        val ok = runCatching {
            val req = Request.Builder()
                .url(clean)
                .header("User-Agent", appHeader)
                .header("Cache-Control", "no-cache")
                .build()
            noRedirectClient.newCall(req).execute().use { it.code in 200..399 }
        }.getOrDefault(false)
        val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        SourceHealth(id = "custom", latencyMs = if (ok) ms else -1L, isOnline = ok)
    }

    suspend fun testLastFmApiKey(apiKey: String, username: String): Boolean = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext false
        val encodedUser = URLEncoder.encode(username.ifBlank { "rj" }, "UTF-8")
        // The key travels in the query string, so this request must never hit the HTTP cache.
        val url = "https://ws.audioscrobbler.com/2.0/?method=user.getinfo&user=$encodedUser&api_key=${URLEncoder.encode(apiKey.trim(), "UTF-8")}&format=json"
        val body = getUncachedString(url) ?: return@withContext false
        // Last.fm answers "method=user.getinfo&error=..." with HTTP 200 + {"error":N,"message":...}.
        // Matching any "error" substring rejects a valid key as soon as a track/artist field happens
        // to contain the word; check the numeric API error code instead.
        val apiError = runCatching { JSONObject(body).optInt("error", 0) }.getOrDefault(0)
        apiError == 0
    }

    suspend fun submitListenBrainzScrobble(
        token: String,
        track: Track,
        listenedAtSec: Long = System.currentTimeMillis() / 1000L,
    ): Boolean = submitListenBrainzRaw(token, track.artist, track.title, track.album, listenedAtSec)

    suspend fun submitListenBrainzRaw(
        token: String,
        artist: String,
        title: String,
        album: String,
        listenedAtSec: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanToken = UrlSafety.stripLineBreaks(token)
        if (cleanToken.isBlank()) return@withContext false
        runCatching {
            val payload = JSONObject().apply {
                put("listen_type", "single")
                put(
                    "payload",
                    JSONArray().put(
                        JSONObject().apply {
                            put("listened_at", listenedAtSec)
                            put(
                                "track_metadata",
                                JSONObject().apply {
                                    put("artist_name", artist)
                                    put("track_name", title)
                                    if (album.isNotBlank()) put("release_name", album)
                                    put(
                                        "additional_info",
                                        JSONObject().apply {
                                            put("media_player", "Gost Music")
                                            put("submission_client", "Gost Music Android")
                                        }
                                    )
                                }
                            )
                        }
                    )
                )
            }
            val req = Request.Builder()
                .url("https://api.listenbrainz.org/1/submit-listens")
                .header("Authorization", "Token $cleanToken")
                .header("User-Agent", appHeader)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }
}

/**
 * Android's `org.json` renders a JSON `null` as the literal string `"null"`, and some providers
 * (iTunes singles, Deezer albums) send explicit nulls. Treat those as absent instead of building
 * tracks/albums literally named "null".
 */
private fun JSONObject.textOrNull(key: String): String? =
    optString(key, "").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
