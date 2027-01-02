package com.example.data.repository

import com.example.data.model.Track
import com.example.data.remote.UrlSafety
import org.json.JSONArray
import org.json.JSONObject

object PlaylistParser {

    /**
     * Parses CSV (Exportify/Spotify), JSON (Nuclear/Gost Music), M3U/M3U8, or plain "Artist - Title" lines
     * into (title, artist) pairs ready for multi-source matching.
     */
    fun parseTrackQueries(rawContent: String, fileNameHint: String = ""): List<Pair<String, String>> {
        val trimmed = rawContent.take(200_000).trim()
        if (trimmed.isBlank()) return emptyList()

        val lowerHint = fileNameHint.lowercase()
        return when {
            lowerHint.endsWith(".json") || trimmed.startsWith("{") || trimmed.startsWith("[") -> parseJson(trimmed)
            lowerHint.endsWith(".m3u") || lowerHint.endsWith(".m3u8") || trimmed.startsWith("#EXTM3U") -> parseM3u(trimmed)
            lowerHint.endsWith(".csv") || looksLikeCsv(trimmed) -> parseCsv(trimmed)
            else -> parsePlainLines(trimmed)
        }.distinctBy { "${it.first.lowercase()}|${it.second.lowercase()}" }.take(60)
    }

    private fun looksLikeCsv(text: String): Boolean {
        val firstLine = text.lineSequence().firstOrNull()?.lowercase().orEmpty()
        return (firstLine.contains("track name") || firstLine.contains("artist name") || firstLine.contains("title,artist"))
    }

    private fun parseJson(text: String): List<Pair<String, String>> = runCatching {
        val array = if (text.startsWith("[")) {
            JSONArray(text)
        } else {
            val obj = JSONObject(text)
            obj.optJSONArray("tracks") ?: obj.optJSONArray("items") ?: JSONArray()
        }
        val out = mutableListOf<Pair<String, String>>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val trackObj = item.optJSONObject("track") ?: item
            val title = trackObj.optString("title").ifBlank { trackObj.optString("name") }.trim()
            val artist = trackObj.optString("artist").ifBlank {
                val artistsArr = trackObj.optJSONArray("artists")
                if (artistsArr != null && artistsArr.length() > 0) {
                    val first = artistsArr.opt(0)
                    when (first) {
                        is JSONObject -> first.optString("name")
                        else -> first?.toString().orEmpty()
                    }
                } else ""
            }.trim()
            if (title.isNotBlank()) out.add(title to artist)
        }
        out
    }.getOrDefault(emptyList())

    private fun parseM3u(text: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        text.lineSequence().forEach { line ->
            val l = line.trim()
            if (l.startsWith("#EXTINF:")) {
                val meta = l.substringAfter(",", "").trim()
                if (meta.isNotBlank()) {
                    out.add(splitArtistTitle(meta))
                }
            }
        }
        return if (out.isNotEmpty()) out else parsePlainLines(text)
    }

    private fun parseCsv(text: String): List<Pair<String, String>> {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.size < 2) return parsePlainLines(text)
        val headers = splitCsvLine(lines.first()).map { it.lowercase().trim() }
        val titleIdx = headers.indexOfFirst { it.contains("track name") || it == "title" || it == "name" }.takeIf { it >= 0 } ?: 0
        // Prefer an exact "artist" column over "album artist" / "artist name" variants.
        val artistIdx = headers.indexOf("artist").takeIf { it >= 0 }
            ?: headers.indexOfFirst { it.contains("artist") }.takeIf { it >= 0 }
            ?: 1

        val out = mutableListOf<Pair<String, String>>()
        for (i in 1 until lines.size) {
            val cols = splitCsvLine(lines[i])
            val title = cols.getOrNull(titleIdx)?.trim().orEmpty()
            val artist = cols.getOrNull(artistIdx)?.trim().orEmpty()
            if (title.isNotBlank()) out.add(title to artist)
        }
        return out
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private fun parsePlainLines(text: String): List<Pair<String, String>> {
        return text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { cleaned ->
                // Strip leading numbered list prefixes like "1. " or standalone "1."
                val stripped = cleaned.replace(Regex("""^\d+[.)]\s*"""), "")
                splitArtistTitle(stripped)
            }
            .filter { it.first.isNotBlank() }
            .toList()
    }

    private fun splitArtistTitle(line: String): Pair<String, String> {
        val separators = listOf(" — ", " – ", " - ", " by ")
        for (sep in separators) {
            val idx = line.indexOf(sep, ignoreCase = true)
            if (idx >= 0) {
                val left = line.substring(0, idx).trim()
                val right = line.substring(idx + sep.length).trim()
                return if (sep.trim().equals("by", ignoreCase = true)) {
                    left to right
                } else {
                    right to left // "Artist - Title" -> (title, artist)
                }
            }
        }
        return line.trim() to ""
    }

    fun exportToJson(playlistName: String, tracks: List<Track>): String {
        val root = JSONObject()
        root.put("app", "Gost Music")
        root.put("version", 1)
        root.put("name", playlistName)
        root.put("exportedAt", System.currentTimeMillis())
        val arr = JSONArray()
        tracks.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("durationMs", t.durationMs)
                    put("source", t.source.name)
                    put("externalUrl", t.externalUrl)
                }
            )
        }
        root.put("tracks", arr)
        return root.toString(2)
    }

    private fun sanitizeM3uField(value: String): String =
        value.replace(Regex("[\\r\\n\\u0000-\\u001F\\u007F]"), " ").trim()

    fun exportToM3u(playlistName: String, tracks: List<Track>): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#PLAYLIST:${sanitizeM3uField(playlistName)}")
        tracks.forEach { t ->
            val secs = (t.durationMs / 1000L).coerceAtLeast(0L)
            val safeArtist = sanitizeM3uField(t.artist)
            val safeTitle = sanitizeM3uField(t.title)
            // Use the same syntax validator as the rest of the app: a bare startsWith("https://")
            // check still lets credential-bearing or malformed hosts into an exported playlist.
            val safeExt = sanitizeM3uField(t.externalUrl).takeIf { UrlSafety.isValidPublicHttpsSyntax(it) }.orEmpty()
            val safeStream = sanitizeM3uField(t.streamUrl).takeIf { UrlSafety.isValidPublicHttpsSyntax(it) }.orEmpty()
            appendLine("#EXTINF:$secs,$safeArtist - $safeTitle")
            appendLine(safeExt.ifBlank { safeStream.ifBlank { "$safeArtist - $safeTitle" } })
        }
    }
}
