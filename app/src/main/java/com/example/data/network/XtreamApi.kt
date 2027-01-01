package com.example.data.network

import android.util.Base64
import com.example.data.local.AccountProfile
import com.example.data.local.CategoryEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.local.MediaType
import com.example.data.local.SeriesEntity
import com.example.data.local.VodEntity
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class MetadataItem(
    val label: String,
    val value: String,
    val category: String = "Details"
)

class XtreamApi(private val http: IptvHttp) {

    private fun apiUrl(account: AccountProfile, action: String? = null, extra: String = ""): String {
        val base = normalizeServerUrl(account.serverUrl)
        val u = URLEncoder.encode(account.username.trim(), "UTF-8")
        val p = URLEncoder.encode(account.password.trim(), "UTF-8")
        val sb = StringBuilder("$base/player_api.php?username=$u&password=$p")
        if (!action.isNullOrBlank()) sb.append("&action=").append(action)
        if (extra.isNotBlank()) sb.append(extra)
        return sb.toString()
    }

    fun authenticate(account: AccountProfile): AccountProfile {
        val raw = http.getString(apiUrl(account))
        val root = JSONObject(raw)
        val userInfo = root.optJSONObject("user_info")
            ?: throw IllegalStateException("Invalid Xtream response: missing user_info")
        val auth = userInfo.optString("auth", "0")
        if (auth != "1" && userInfo.optInt("auth", 0) != 1) {
            throw IllegalStateException("Authentication failed. Check username or password.")
        }
        val status = userInfo.optString("status", "Active")
        // exp_date arrives as unix seconds, but some panels send
        // it as a JSON number, milliseconds, or null/"null".
        // Parse all of those; 0 means provider sent no expiry
        // (header pill then shows the "Active" fallback).
        val expRaw = userInfo.opt("exp_date")
        val expParsed = when (expRaw) {
            is Number -> expRaw.toLong()
            is String -> expRaw.trim().toLongOrNull()
                ?: expRaw.trim().toDoubleOrNull()?.toLong()
                ?: 0L
            else -> 0L
        }
        val expDate = if (expParsed > 100_000_000_000L) {
            expParsed / 1000L
        } else {
            expParsed.coerceAtLeast(0L)
        }
        val activeCons = userInfo.optString("active_cons", "0").toIntOrNull() ?: 0
        val maxCons = userInfo.optString("max_connections", "1").toIntOrNull()?.coerceAtLeast(1) ?: 1
        return account.copy(
            serverUrl = normalizeServerUrl(account.serverUrl),
            status = status,
            expiryEpochSec = expDate,
            activeConnections = activeCons,
            maxConnections = maxCons
        )
    }

    fun fetchCategories(account: AccountProfile, type: MediaType): List<CategoryEntity> {
        val action = when (type) {
            MediaType.LIVE -> "get_live_categories"
            MediaType.VOD -> "get_vod_categories"
            MediaType.SERIES -> "get_series_categories"
            MediaType.EPISODE -> return emptyList()
        }
        val raw = http.getString(apiUrl(account, action))
        val arr = parseArraySafely(raw)
        val list = ArrayList<CategoryEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("category_id").ifBlank { continue }
            val name = obj.optString("category_name").ifBlank { "Category $id" }
            list.add(
                CategoryEntity(
                    mediaType = type.name,
                    categoryId = id,
                    categoryName = name,
                    sortOrder = i
                )
            )
        }
        return list
    }

    fun fetchLiveChannels(account: AccountProfile): List<LiveChannelEntity> {
        val raw = http.getString(apiUrl(account, "get_live_streams"))
        val arr = parseArraySafely(raw)
        val list = ArrayList<LiveChannelEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id").toIntOrNull()
                ?: obj.optInt("stream_id", -1).takeIf { it > 0 } ?: continue
            val name = obj.optString("name").ifBlank { "Channel $streamId" }
            val num = obj.optString("num").toIntOrNull() ?: (i + 1)
            val icon = obj.optString("stream_icon").takeIf { it != "null" }.orEmpty()
            val epgId = obj.optString("epg_channel_id").takeIf { it != "null" }.orEmpty()
            val catId = obj.optString("category_id").takeIf { it != "null" }.orEmpty()
            val tvArchive = obj.optString("tv_archive").toIntOrNull() ?: obj.optInt("tv_archive", 0)
            val archiveDuration = obj.optString("tv_archive_duration").toIntOrNull()
                ?: obj.optInt("tv_archive_duration", 0)
            list.add(
                LiveChannelEntity(
                    streamId = streamId,
                    num = num,
                    name = name,
                    streamIcon = icon,
                    epgChannelId = epgId,
                    categoryId = catId,
                    qualityTag = detectQualityTag(name),
                    tvArchive = tvArchive,
                    tvArchiveDuration = archiveDuration
                )
            )
        }
        return list
    }

    fun fetchVodStreams(account: AccountProfile): List<VodEntity> {
        val raw = http.getString(apiUrl(account, "get_vod_streams"))
        val arr = parseArraySafely(raw)
        val list = ArrayList<VodEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id").toIntOrNull()
                ?: obj.optInt("stream_id", -1).takeIf { it > 0 } ?: continue
            val name = obj.optString("name").ifBlank { "Movie $streamId" }
            list.add(
                VodEntity(
                    streamId = streamId,
                    name = name,
                    streamIcon = obj.optString("stream_icon").takeIf { it != "null" }.orEmpty(),
                    categoryId = obj.optString("category_id").takeIf { it != "null" }.orEmpty(),
                    rating = obj.optString("rating").takeIf { it != "null" && it != "0" }.orEmpty(),
                    containerExtension = obj.optString("container_extension", "mp4").ifBlank { "mp4" },
                    added = normalizeEpochSeconds(obj.optString("added")),
                    providerOrder = i
                )
            )
        }
        return list
    }

    fun fetchVodInfo(account: AccountProfile, base: VodEntity): VodEntity {
        val raw = http.getString(apiUrl(account, "get_vod_info", "&vod_id=${base.streamId}"))
        val root = JSONObject(raw)
        val info = root.optJSONObject("info")
        val movieData = root.optJSONObject("movie_data")

        val backdrop = extractBackdrop(info)
            .ifBlank { base.backdropUrl }
            .ifBlank { base.streamIcon }
        val plot = firstNonBlank(
            info?.optString("plot"),
            info?.optString("description")
        ).ifBlank { base.plot }
        val cast = firstNonBlank(
            info?.optString("cast"),
            info?.optString("actors")
        ).ifBlank { base.cast }
        val director = firstNonBlank(
            info?.optString("director")
        ).ifBlank { base.director }
        val releaseDate = firstNonBlank(
            info?.optString("releasedate"),
            info?.optString("releaseDate"),
            info?.optString("release_date")
        ).ifBlank { base.releaseDate }
        val durationSecs = firstNonBlank(info?.optString("duration_secs"))
        val duration = firstNonBlank(
            info?.optString("duration"),
            formatDurationSecs(durationSecs)
        ).ifBlank { base.duration }
        val rating = firstNonBlank(
            info?.optString("rating")?.takeIf { !isZeroNumber(it) }
        ).ifBlank { base.rating }
        val containerExt = firstNonBlank(
            movieData?.optString("container_extension"),
            info?.optString("container_extension")
        ).ifBlank { base.containerExtension }

        val metadata = mutableListOf<MetadataItem>()
        val seenKeys = mutableSetOf<String>()
        val infoConsumed = mutableSetOf<String>()
        val movieDataConsumed = mutableSetOf<String>()

        fun addItem(category: String, label: String, value: String?) {
            val clean = cleanValue(value)
            if (clean.isBlank()) return
            val key = "${category.lowercase(Locale.US)}|${label.lowercase(Locale.US)}"
            if (seenKeys.add(key)) {
                metadata.add(MetadataItem(label = label, value = clean, category = category))
            }
        }

        // Overview & Credits
        infoConsumed += setOf("o_name", "name", "title", "genre", "director", "cast", "actors", "writer", "country", "studio", "production", "plot", "description", "backdrop_path", "cover_big", "movie_image")
        addItem(CAT_OVERVIEW, "Original Title", info?.optString("o_name"))
        addItem(CAT_OVERVIEW, "Genre", info?.optString("genre"))
        addItem(CAT_OVERVIEW, "Director", director)
        addItem(CAT_OVERVIEW, "Cast", cast)
        addItem(CAT_OVERVIEW, "Writer", info?.optString("writer"))
        addItem(CAT_OVERVIEW, "Country", info?.optString("country"))
        addItem(CAT_OVERVIEW, "Studio", firstNonBlank(info?.optString("studio"), info?.optString("production")))

        // Release & Ratings
        infoConsumed += setOf("releasedate", "releaseDate", "release_date", "year", "duration", "duration_secs", "age", "mpaa_rating", "rating", "rating_5based", "rating_count_kinopoisk", "tmdb_id", "imdb_id", "youtube_trailer", "kinopoisk_url", "tmdb_url")
        addItem(CAT_RELEASE, "Release Date", releaseDate)
        addItem(CAT_RELEASE, "Year", info?.optString("year"))
        addItem(CAT_RELEASE, "Duration", duration)
        addItem(CAT_RELEASE, "Age Rating", info?.optString("age"))
        addItem(CAT_RELEASE, "MPAA Rating", info?.optString("mpaa_rating"))
        addItem(CAT_RELEASE, "Rating", rating.takeIf { it.isNotBlank() && !isZeroNumber(it) }?.let { "$it / 10" })
        addItem(CAT_RELEASE, "Rating (5-Star)", info?.optString("rating_5based")?.takeIf { !isZeroNumber(it) }?.let { "$it / 5" })
        addItem(CAT_RELEASE, "Kinopoisk Votes", info?.optString("rating_count_kinopoisk")?.takeIf { !isZeroNumber(it) })
        val tmdbId = cleanValue(info?.optString("tmdb_id")).takeIf { !isZeroNumber(it) }.orEmpty()
        addItem(CAT_RELEASE, "TMDB ID", tmdbId)
        val imdbId = cleanValue(info?.optString("imdb_id"))
        addItem(CAT_RELEASE, "IMDb ID", imdbId)
        val trailer = formatYoutubeTrailer(info?.optString("youtube_trailer").orEmpty())
        addItem(CAT_RELEASE, "YouTube Trailer", trailer)
        val tmdbUrl = cleanValue(info?.optString("tmdb_url")).ifBlank {
            if (tmdbId.isNotBlank() && tmdbId.all { it.isDigit() }) "https://www.themoviedb.org/movie/$tmdbId" else ""
        }
        addItem(CAT_RELEASE, "TMDB Link", tmdbUrl)
        addItem(CAT_RELEASE, "Kinopoisk Link", cleanValue(info?.optString("kinopoisk_url")))
        if (imdbId.startsWith("tt")) {
            addItem(CAT_RELEASE, "IMDb Link", "https://www.imdb.com/title/$imdbId/")
        }

        // Video & Audio streams + Subtitles
        infoConsumed += setOf("video", "audio", "subtitles")
        appendVideoMetadata(info?.optJSONObject("video"), metadata, seenKeys)
        appendAudioMetadata(info?.optJSONObject("audio"), metadata, seenKeys)
        appendSubtitlesMetadata(info?.opt("subtitles"), metadata, seenKeys)

        // Provider Info
        infoConsumed += setOf("bitrate", "added", "custom_sid", "category_id", "stream_id", "container_extension")
        movieDataConsumed += setOf("stream_id", "name", "added", "category_id", "container_extension", "custom_sid", "direct_source")
        addItem(CAT_PROVIDER, "Container", containerExt.uppercase(Locale.US))
        val overallBitrate = firstNonBlank(info?.optString("bitrate"), movieData?.optString("bitrate"))
        addItem(CAT_PROVIDER, "Overall Bitrate", formatBitrate(overallBitrate, isKbps = true))
        addItem(CAT_PROVIDER, "Stream ID", firstNonBlank(movieData?.optString("stream_id"), base.streamId.toString()))
        addItem(CAT_PROVIDER, "Category ID", firstNonBlank(movieData?.optString("category_id"), info?.optString("category_id"), base.categoryId))
        val addedRaw = firstNonBlank(movieData?.optString("added"), info?.optString("added"), base.added.takeIf { it > 0L }?.toString())
        addItem(CAT_PROVIDER, "Added", formatEpochDate(addedRaw))
        addItem(CAT_PROVIDER, "Custom SID", firstNonBlank(movieData?.optString("custom_sid"), info?.optString("custom_sid")))

        // Dynamic catch-all for any extra keys from provider
        if (info != null) {
            extractDynamicMetadata(info, infoConsumed, CAT_MORE, metadata, seenKeys)
        }
        if (movieData != null) {
            extractDynamicMetadata(movieData, movieDataConsumed, CAT_MORE, metadata, seenKeys)
        }
        extractDynamicMetadata(root, setOf("info", "movie_data"), CAT_MORE, metadata, seenKeys)

        return base.copy(
            plot = plot,
            cast = cast,
            director = director,
            releaseDate = releaseDate,
            duration = duration,
            rating = rating,
            containerExtension = containerExt,
            backdropUrl = backdrop,
            metadataJson = encodeMetadata(metadata),
            detailLoaded = true
        )
    }

    fun fetchSeries(account: AccountProfile): List<SeriesEntity> {
        val raw = http.getString(apiUrl(account, "get_series"))
        val arr = parseArraySafely(raw)
        val list = ArrayList<SeriesEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val seriesId = obj.optString("series_id").toIntOrNull()
                ?: obj.optInt("series_id", -1).takeIf { it > 0 } ?: continue
            val backdrop = obj.optJSONArray("backdrop_path")?.optString(0).orEmpty()
            list.add(
                SeriesEntity(
                    seriesId = seriesId,
                    name = obj.optString("name").ifBlank { "Series $seriesId" },
                    cover = obj.optString("cover").takeIf { it != "null" }.orEmpty(),
                    categoryId = obj.optString("category_id").takeIf { it != "null" }.orEmpty(),
                    rating = obj.optString("rating").takeIf { it != "null" && it != "0" }.orEmpty(),
                    plot = obj.optString("plot").takeIf { it != "null" }.orEmpty(),
                    cast = obj.optString("cast").takeIf { it != "null" }.orEmpty(),
                    director = obj.optString("director").takeIf { it != "null" }.orEmpty(),
                    releaseDate = obj.optString("releaseDate").takeIf { it != "null" }.orEmpty(),
                    genre = obj.optString("genre").takeIf { it != "null" }.orEmpty(),
                    backdropUrl = backdrop,
                    lastModified = normalizeEpochSeconds(obj.optString("last_modified")),
                    providerOrder = i
                )
            )
        }
        return list
    }

    fun fetchSeriesInfo(account: AccountProfile, base: SeriesEntity): Pair<SeriesEntity, List<EpisodeEntity>> {
        val raw = http.getString(apiUrl(account, "get_series_info", "&series_id=${base.seriesId}"))
        val root = JSONObject(raw)
        val info = root.optJSONObject("info")
        val seasonsArr = root.optJSONArray("seasons")
        val episodesObj = root.optJSONObject("episodes")

        val plot = firstNonBlank(info?.optString("plot"), info?.optString("description")).ifBlank { base.plot }
        val cast = firstNonBlank(info?.optString("cast"), info?.optString("actors")).ifBlank { base.cast }
        val director = firstNonBlank(info?.optString("director")).ifBlank { base.director }
        val genre = firstNonBlank(info?.optString("genre")).ifBlank { base.genre }
        val rating = firstNonBlank(info?.optString("rating")?.takeIf { !isZeroNumber(it) }).ifBlank { base.rating }
        val releaseDate = firstNonBlank(
            info?.optString("releaseDate"),
            info?.optString("releasedate"),
            info?.optString("release_date")
        ).ifBlank { base.releaseDate }
        val backdrop = extractBackdrop(info)
            .ifBlank { base.backdropUrl }
            .ifBlank { base.cover }

        val seriesMeta = mutableListOf<MetadataItem>()
        val seriesSeen = mutableSetOf<String>()
        val seriesConsumed = mutableSetOf(
            "name", "title", "plot", "description", "cover", "cover_big", "movie_image",
            "backdrop_path", "cast", "actors", "director", "genre", "country", "studio",
            "production", "releaseDate", "releasedate", "release_date", "age", "mpaa_rating",
            "episode_run_time", "rating", "rating_5based", "rating_count_kinopoisk",
            "tmdb_id", "imdb_id", "youtube_trailer", "tmdb_url", "kinopoisk_url",
            "category_id", "last_modified", "series_id"
        )

        fun addSeriesItem(category: String, label: String, value: String?) {
            val clean = cleanValue(value)
            if (clean.isBlank()) return
            val key = "${category.lowercase(Locale.US)}|${label.lowercase(Locale.US)}"
            if (seriesSeen.add(key)) {
                seriesMeta.add(MetadataItem(label = label, value = clean, category = category))
            }
        }

        // Overview & Credits
        addSeriesItem(CAT_OVERVIEW, "Genre", genre)
        addSeriesItem(CAT_OVERVIEW, "Director", director)
        addSeriesItem(CAT_OVERVIEW, "Cast", cast)
        addSeriesItem(CAT_OVERVIEW, "Country", info?.optString("country"))
        addSeriesItem(CAT_OVERVIEW, "Studio", firstNonBlank(info?.optString("studio"), info?.optString("production")))

        // Release & Ratings
        addSeriesItem(CAT_RELEASE, "Release Date", releaseDate)
        val runTime = cleanValue(info?.optString("episode_run_time"))
        addSeriesItem(
            CAT_RELEASE,
            "Episode Runtime",
            if (runTime.isNotBlank() && runTime.all { it.isDigit() }) "$runTime min" else runTime
        )
        addSeriesItem(CAT_RELEASE, "Age Rating", info?.optString("age"))
        addSeriesItem(CAT_RELEASE, "MPAA Rating", info?.optString("mpaa_rating"))
        addSeriesItem(CAT_RELEASE, "Rating", rating.takeIf { it.isNotBlank() && !isZeroNumber(it) }?.let { "$it / 10" })
        addSeriesItem(CAT_RELEASE, "Rating (5-Star)", info?.optString("rating_5based")?.takeIf { !isZeroNumber(it) }?.let { "$it / 5" })
        addSeriesItem(CAT_RELEASE, "Kinopoisk Votes", info?.optString("rating_count_kinopoisk")?.takeIf { !isZeroNumber(it) })
        val tmdbId = cleanValue(info?.optString("tmdb_id")).takeIf { !isZeroNumber(it) }.orEmpty()
        addSeriesItem(CAT_RELEASE, "TMDB ID", tmdbId)
        val imdbId = cleanValue(info?.optString("imdb_id"))
        addSeriesItem(CAT_RELEASE, "IMDb ID", imdbId)
        addSeriesItem(CAT_RELEASE, "YouTube Trailer", formatYoutubeTrailer(info?.optString("youtube_trailer").orEmpty()))
        val tmdbUrl = cleanValue(info?.optString("tmdb_url")).ifBlank {
            if (tmdbId.isNotBlank() && tmdbId.all { it.isDigit() }) "https://www.themoviedb.org/tv/$tmdbId" else ""
        }
        addSeriesItem(CAT_RELEASE, "TMDB Link", tmdbUrl)
        addSeriesItem(CAT_RELEASE, "Kinopoisk Link", cleanValue(info?.optString("kinopoisk_url")))
        if (imdbId.startsWith("tt")) {
            addSeriesItem(CAT_RELEASE, "IMDb Link", "https://www.imdb.com/title/$imdbId/")
        }

        val episodes = mutableListOf<EpisodeEntity>()
        var seasonCount = 0
        if (episodesObj != null) {
            val keys = episodesObj.keys()
            while (keys.hasNext()) {
                val seasonKey = keys.next()
                val arr = episodesObj.optJSONArray(seasonKey) ?: continue
                if (arr.length() > 0) seasonCount++
                for (i in 0 until arr.length()) {
                    val ep = arr.optJSONObject(i) ?: continue
                    val id = ep.optString("id").ifBlank { continue }
                    val infoObj = ep.optJSONObject("info")
                    val epNum = ep.optString("episode_num").toIntOrNull() ?: (i + 1)
                    val seasonNum = ep.optString("season").toIntOrNull()
                        ?: seasonKey.toIntOrNull() ?: 1
                    val epExt = firstNonBlank(ep.optString("container_extension"), "mp4")
                    val epDurationSecs = firstNonBlank(infoObj?.optString("duration_secs"))
                    val epDuration = firstNonBlank(
                        infoObj?.optString("duration"),
                        formatDurationSecs(epDurationSecs)
                    )
                    val epPlot = firstNonBlank(infoObj?.optString("plot"), infoObj?.optString("description"))
                    val epStill = firstNonBlank(
                        infoObj?.optString("movie_image"),
                        infoObj?.optString("cover_big")
                    )

                    val epMeta = mutableListOf<MetadataItem>()
                    val epSeen = mutableSetOf<String>()
                    fun addEpItem(category: String, label: String, value: String?) {
                        val clean = cleanValue(value)
                        if (clean.isBlank()) return
                        val key = "${category.lowercase(Locale.US)}|${label.lowercase(Locale.US)}"
                        if (epSeen.add(key)) {
                            epMeta.add(MetadataItem(label = label, value = clean, category = category))
                        }
                    }

                    addEpItem(CAT_RELEASE, "Air Date", firstNonBlank(infoObj?.optString("releasedate"), infoObj?.optString("releaseDate"), infoObj?.optString("air_date")))
                    addEpItem(CAT_RELEASE, "Duration", epDuration)
                    addEpItem(CAT_RELEASE, "Rating", infoObj?.optString("rating")?.takeIf { !isZeroNumber(it) }?.let { "$it / 10" })
                    addEpItem(CAT_RELEASE, "TMDB ID", infoObj?.optString("tmdb_id")?.takeIf { !isZeroNumber(it) })
                    appendVideoMetadata(infoObj?.optJSONObject("video"), epMeta, epSeen)
                    appendAudioMetadata(infoObj?.optJSONObject("audio"), epMeta, epSeen)
                    appendSubtitlesMetadata(infoObj?.opt("subtitles"), epMeta, epSeen)
                    addEpItem(CAT_PROVIDER, "Container", epExt.uppercase(Locale.US))
                    addEpItem(CAT_PROVIDER, "Overall Bitrate", formatBitrate(infoObj?.optString("bitrate").orEmpty(), isKbps = true))
                    addEpItem(CAT_PROVIDER, "Episode ID", id)
                    addEpItem(CAT_PROVIDER, "Added", formatEpochDate(ep.optString("added")))
                    addEpItem(CAT_PROVIDER, "Custom SID", ep.optString("custom_sid"))

                    if (infoObj != null) {
                        extractDynamicMetadata(
                            infoObj,
                            setOf("plot", "description", "duration", "duration_secs", "releasedate", "releaseDate", "air_date", "rating", "tmdb_id", "movie_image", "cover_big", "video", "audio", "subtitles", "bitrate"),
                            CAT_MORE,
                            epMeta,
                            epSeen
                        )
                    }
                    extractDynamicMetadata(
                        ep,
                        setOf("id", "episode_num", "season", "title", "container_extension", "info", "added", "custom_sid", "direct_source"),
                        CAT_MORE,
                        epMeta,
                        epSeen
                    )

                    episodes.add(
                        EpisodeEntity(
                            episodeId = id,
                            seriesId = base.seriesId,
                            seasonNumber = seasonNum,
                            episodeNumber = epNum,
                            title = ep.optString("title").ifBlank { "Episode $epNum" },
                            containerExtension = epExt,
                            plot = epPlot,
                            duration = epDuration,
                            stillUrl = epStill,
                            metadataJson = encodeMetadata(epMeta)
                        )
                    )
                }
            }
        }

        // Provider Info for Series
        val totalSeasons = maxOf(seasonCount, seasonsArr?.length() ?: 0)
        if (totalSeasons > 0) addSeriesItem(CAT_PROVIDER, "Seasons", totalSeasons.toString())
        if (episodes.isNotEmpty()) addSeriesItem(CAT_PROVIDER, "Total Episodes", episodes.size.toString())
        addSeriesItem(CAT_PROVIDER, "Series ID", base.seriesId.toString())
        addSeriesItem(CAT_PROVIDER, "Category ID", firstNonBlank(info?.optString("category_id"), base.categoryId))
        val lastModRaw = firstNonBlank(info?.optString("last_modified"), base.lastModified.takeIf { it > 0L }?.toString())
        addSeriesItem(CAT_PROVIDER, "Last Updated", formatEpochDate(lastModRaw))

        if (info != null) {
            extractDynamicMetadata(info, seriesConsumed, CAT_MORE, seriesMeta, seriesSeen)
        }
        extractDynamicMetadata(root, setOf("info", "episodes", "seasons"), CAT_MORE, seriesMeta, seriesSeen)

        val updated = base.copy(
            plot = plot,
            cast = cast,
            director = director,
            genre = genre,
            rating = rating,
            releaseDate = releaseDate,
            backdropUrl = backdrop,
            metadataJson = encodeMetadata(seriesMeta),
            detailLoaded = true
        )
        return updated to episodes
    }

    fun fetchShortEpg(account: AccountProfile, channel: LiveChannelEntity, limit: Int = 12): List<EpgProgramEntity> {
        val raw = http.getString(
            apiUrl(account, "get_short_epg", "&stream_id=${channel.streamId}&limit=$limit")
        )
        val root = JSONObject(raw)
        val listings = root.optJSONArray("epg_listings") ?: return emptyList()
        val result = ArrayList<EpgProgramEntity>(listings.length())
        for (i in 0 until listings.length()) {
            val obj = listings.optJSONObject(i) ?: continue
            val startSec = obj.optString("start_timestamp").toLongOrNull()
                ?: parseUtcString(obj.optString("start"))
            val endSec = obj.optString("stop_timestamp").toLongOrNull()
                ?: parseUtcString(obj.optString("end"))
            if (startSec <= 0L || endSec <= startSec) continue
            val title = decodeMaybeBase64(obj.optString("title"))
            val desc = decodeMaybeBase64(obj.optString("description"))
            val hasArchive = obj.optString("has_archive") == "1" || obj.optInt("has_archive", 0) == 1 ||
                channel.tvArchive == 1
            result.add(
                EpgProgramEntity(
                    id = "${channel.streamId}_$startSec",
                    epgChannelId = channel.epgChannelId.ifBlank { channel.streamId.toString() },
                    streamId = channel.streamId,
                    title = title.ifBlank { "Scheduled Programme" },
                    description = desc,
                    startUtcMs = startSec * 1000L,
                    endUtcMs = endSec * 1000L,
                    hasArchive = hasArchive
                )
            )
        }
        return result
    }

    companion object {
        fun normalizeServerUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "http://$trimmed"
            }
        }

        private fun encodeSegment(raw: String): String =
            URLEncoder.encode(raw.trim(), "UTF-8").replace("+", "%20")

        fun buildLiveUrl(account: AccountProfile, streamId: Int, ext: String): String {
            val base = normalizeServerUrl(account.serverUrl)
            val u = encodeSegment(account.username)
            val p = encodeSegment(account.password)
            return if (ext.isBlank()) {
                "$base/$u/$p/$streamId"
            } else {
                "$base/live/$u/$p/$streamId.$ext"
            }
        }

        fun buildShortLiveTsUrl(account: AccountProfile, streamId: Int): String {
            val base = normalizeServerUrl(account.serverUrl)
            val u = encodeSegment(account.username)
            val p = encodeSegment(account.password)
            return "$base/$u/$p/$streamId.ts"
        }

        fun buildLegacyLiveUrl(account: AccountProfile, streamId: Int): String {
            val base = normalizeServerUrl(account.serverUrl)
            val u = encodeSegment(account.username)
            val p = encodeSegment(account.password)
            return "$base/$u/$p/$streamId"
        }

        fun buildCatchupUrl(
            account: AccountProfile,
            streamId: Int,
            startUtcMs: Long,
            durationMins: Int,
            ext: String = "ts"
        ): String {
            val base = normalizeServerUrl(account.serverUrl)
            val u = encodeSegment(account.username)
            val p = encodeSegment(account.password)
            val formatter = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val startParam = formatter.format(Date(startUtcMs))
            val safeDuration = durationMins.coerceAtLeast(1)
            return "$base/timeshift/$u/$p/$safeDuration/$startParam/$streamId.$ext"
        }

        fun buildVodUrl(account: AccountProfile, streamId: Int, ext: String): String {
            val base = normalizeServerUrl(account.serverUrl)
            val u = encodeSegment(account.username)
            val p = encodeSegment(account.password)
            val safeExt = ext.ifBlank { "mp4" }
            return "$base/movie/$u/$p/$streamId.$safeExt"
        }

        fun buildSeriesEpisodeUrl(account: AccountProfile, episodeId: String, ext: String): String {
            val base = normalizeServerUrl(account.serverUrl)
            val u = encodeSegment(account.username)
            val p = encodeSegment(account.password)
            val safeExt = ext.ifBlank { "mp4" }
            return "$base/series/$u/$p/$episodeId.$safeExt"
        }

        private fun parseArraySafely(raw: String): JSONArray {
            val trimmed = raw.trim()
            // A non-array body (HTML error page, auth JSON, empty reply) is a
            // failure, not an empty catalog. Throwing here stops sync from
            // clearing existing data on a bad server response.
            if (!trimmed.startsWith("[")) {
                throw IllegalStateException(
                    "Unexpected server response. Keeping existing data."
                )
            }
            return JSONArray(trimmed)
        }

        private fun decodeMaybeBase64(value: String): String {
            if (value.isBlank() || value == "null") return ""
            return runCatching {
                val decoded = Base64.decode(value, Base64.DEFAULT)
                val text = String(decoded, Charsets.UTF_8)
                // Only accept decoded string if it contains printable characters
                if (text.isNotBlank() && text.none { it.code < 9 || (it.code in 14..31) }) {
                    text.trim()
                } else {
                    value
                }
            }.getOrDefault(value)
        }

        private fun parseUtcString(raw: String): Long {
            if (raw.isBlank() || raw == "null") return 0L
            return runCatching {
                val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                (fmt.parse(raw)?.time ?: 0L) / 1000L
            }.getOrDefault(0L)
        }

        private fun normalizeEpochSeconds(raw: String): Long {
            val cleaned = raw.trim()
            if (cleaned.isBlank() || cleaned == "null") return 0L
            val numeric = cleaned.toLongOrNull()
            if (numeric != null && numeric > 0L) {
                return if (numeric > 10_000_000_000L) numeric / 1000L else numeric
            }
            return parseUtcString(cleaned)
        }

        private const val CAT_OVERVIEW = "Overview & Credits"
        private const val CAT_RELEASE = "Release & Ratings"
        private const val CAT_VIDEO = "Video Stream"
        private const val CAT_AUDIO = "Audio Stream"
        private const val CAT_PROVIDER = "Provider Info"
        private const val CAT_MORE = "Additional Metadata"
        private const val MAX_DYNAMIC_ITEMS = 60
        private const val MAX_VALUE_LENGTH = 240

        private val SENSITIVE_KEY_EXACT = setOf(
            "password", "passwd", "pass", "pwd", "username", "user", "token",
            "access_token", "refresh_token", "secret", "direct_source", "apikey",
            "api_key", "signature", "cookie", "authorization", "auth"
        )

        private val EXCLUDED_MEDIA_KEYS = setOf(
            "backdrop_path", "cover", "cover_big", "movie_image", "stream_icon",
            "plot", "description", "episodes"
        )

        fun encodeMetadata(items: List<MetadataItem>): String {
            if (items.isEmpty()) return "[]"
            val arr = JSONArray()
            for (item in items) {
                arr.put(
                    JSONObject()
                        .put("label", item.label)
                        .put("value", item.value)
                        .put("category", item.category)
                )
            }
            return arr.toString()
        }

        fun decodeMetadata(json: String): List<MetadataItem> {
            if (json.isBlank() || json == "[]") return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                val out = ArrayList<MetadataItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val label = obj.optString("label").trim()
                    val value = obj.optString("value").trim()
                    if (label.isBlank() || value.isBlank()) continue
                    val category = obj.optString("category", "Details").ifBlank { "Details" }
                    out.add(MetadataItem(label = label, value = value, category = category))
                }
                out
            }.getOrDefault(emptyList())
        }

        private fun extractBackdrop(info: JSONObject?): String {
            if (info == null) return ""
            val arr = info.optJSONArray("backdrop_path")
            if (arr != null && arr.length() > 0) {
                val first = cleanValue(arr.optString(0))
                if (first.isNotBlank()) return first
            }
            val single = cleanValue(info.optString("backdrop_path"))
            if (single.startsWith("http")) return single
            return firstNonBlank(info.optString("movie_image"), info.optString("cover_big"))
        }

        private fun firstNonBlank(vararg values: String?): String {
            for (v in values) {
                val clean = cleanValue(v)
                if (clean.isNotBlank()) return clean
            }
            return ""
        }

        private fun cleanValue(raw: Any?): String {
            if (raw == null || raw === JSONObject.NULL) return ""
            val s = raw.toString().trim()
            if (s.isEmpty() || s.equals("null", ignoreCase = true) ||
                s.equals("n/a", ignoreCase = true) ||
                s.equals("none", ignoreCase = true) ||
                s == "[]" || s == "{}"
            ) {
                return ""
            }
            return if (s.length > MAX_VALUE_LENGTH) s.take(MAX_VALUE_LENGTH - 1) + "…" else s
        }

        private fun isZeroNumber(raw: String): Boolean {
            val cleaned = raw.trim()
            val d = cleaned.toDoubleOrNull() ?: return false
            return d == 0.0
        }

        private fun isSensitiveOrExcluded(rawKey: String): Boolean {
            val lower = rawKey.trim().lowercase(Locale.US)
            if (lower in SENSITIVE_KEY_EXACT || lower in EXCLUDED_MEDIA_KEYS) return true
            val parts = lower.split('_', '-', '.', ' ')
            return parts.any { it in SENSITIVE_KEY_EXACT }
        }

        private fun formatKeyLabel(rawKey: String): String {
            val withSpaces = rawKey
                .replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")
                .replace('_', ' ')
                .replace('-', ' ')
                .replace('.', ' ')
                .trim()
            return withSpaces
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" ") { word ->
                    when (val lw = word.lowercase(Locale.US)) {
                        "id", "url", "uri", "sid", "hd", "uhd", "fps", "hdr", "mpaa", "tmdb", "tv", "sar", "dar", "pts" -> lw.uppercase(Locale.US)
                        "imdb" -> "IMDb"
                        "epg" -> "EPG"
                        "pix" -> "Pixel"
                        "fmt" -> "Format"
                        "avg" -> "Avg"
                        "lang" -> "Language"
                        "o" -> "Original"
                        else -> lw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                    }
                }
        }

        private fun formatEpochDate(raw: String): String {
            val sec = normalizeEpochSeconds(raw)
            if (sec <= 0L) return cleanValue(raw)
            return runCatching {
                SimpleDateFormat("d MMM yyyy, HH:mm", Locale.US).format(Date(sec * 1000L))
            }.getOrDefault("")
        }

        private fun formatDurationSecs(raw: String): String {
            val total = raw.trim().toLongOrNull() ?: return ""
            if (total <= 0L) return ""
            val h = total / 3600L
            val m = (total % 3600L) / 60L
            val s = total % 60L
            return when {
                h > 0L -> String.format(Locale.US, "%dh %02dm %02ds", h, m, s)
                m > 0L -> String.format(Locale.US, "%dm %02ds", m, s)
                else -> "${s}s"
            }
        }

        private fun formatBitrate(raw: String, isKbps: Boolean = false): String {
            val cleaned = raw.trim()
            val num = cleaned.toDoubleOrNull() ?: return cleanValue(cleaned)
            if (num <= 0.0) return ""
            val kbps = if (isKbps) num else num / 1000.0
            return if (kbps >= 1000.0) {
                String.format(Locale.US, "%.2f Mbps", kbps / 1000.0)
            } else {
                String.format(Locale.US, "%.0f kbps", kbps)
            }
        }

        private fun formatFrameRate(raw: String): String {
            val cleaned = raw.trim()
            if (cleaned.isBlank() || cleaned == "0/0") return ""
            if (cleaned.contains('/')) {
                val parts = cleaned.split('/')
                val num = parts.getOrNull(0)?.toDoubleOrNull() ?: return cleaned
                val den = parts.getOrNull(1)?.toDoubleOrNull() ?: return cleaned
                if (den <= 0.0 || num <= 0.0) return ""
                val fps = num / den
                return if (fps % 1.0 == 0.0) "${fps.toInt()} fps"
                else String.format(Locale.US, "%.3f fps", fps).trimEnd('0').trimEnd('.')
            }
            val fps = cleaned.toDoubleOrNull() ?: return cleaned
            if (fps <= 0.0) return ""
            return if (fps % 1.0 == 0.0) "${fps.toInt()} fps" else String.format(Locale.US, "%.2f fps", fps)
        }

        private fun formatSampleRate(raw: String): String {
            val hz = raw.trim().toDoubleOrNull() ?: return cleanValue(raw)
            if (hz <= 0.0) return ""
            val khz = hz / 1000.0
            return if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
        }

        private fun formatYoutubeTrailer(raw: String): String {
            val clean = cleanValue(raw)
            if (clean.isBlank()) return ""
            if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) return clean
            val idPattern = Regex("^[A-Za-z0-9_-]{8,15}$")
            return if (idPattern.matches(clean)) "https://www.youtube.com/watch?v=$clean" else clean
        }

        private fun formatCodec(raw: String): String {
            val lower = raw.trim().lowercase(Locale.US)
            return when (lower) {
                "" -> ""
                "hevc", "h265" -> "HEVC / H.265"
                "h264", "avc" -> "H.264 / AVC"
                "av1" -> "AV1"
                "vp9" -> "VP9"
                "vp8" -> "VP8"
                "mpeg4" -> "MPEG-4"
                "mpeg2video" -> "MPEG-2"
                "aac" -> "AAC"
                "ac3" -> "Dolby Digital (AC-3)"
                "eac3" -> "Dolby Digital+ (E-AC-3)"
                "truehd" -> "Dolby TrueHD"
                "dts" -> "DTS"
                "mp3" -> "MP3"
                "opus" -> "Opus"
                "flac" -> "FLAC"
                "pcm_s16le", "pcm_s24le" -> "PCM (${lower.uppercase(Locale.US)})"
                else -> lower.uppercase(Locale.US)
            }
        }

        private fun formatResolution(width: Int, height: Int): String {
            if (width <= 0 || height <= 0) return ""
            val tag = when {
                width >= 3800 || height >= 2100 -> "4K UHD"
                width >= 2500 || height >= 1400 -> "1440p QHD"
                width >= 1900 || height >= 1000 -> "1080p Full HD"
                width >= 1200 || height >= 700 -> "720p HD"
                else -> "SD"
            }
            return "${width}×${height} ($tag)"
        }

        private fun appendVideoMetadata(
            video: JSONObject?,
            target: MutableList<MetadataItem>,
            seenKeys: MutableSet<String>
        ) {
            if (video == null) return
            fun add(label: String, value: String?) {
                val clean = cleanValue(value)
                if (clean.isBlank()) return
                val key = "${CAT_VIDEO.lowercase(Locale.US)}|${label.lowercase(Locale.US)}"
                if (seenKeys.add(key)) target.add(MetadataItem(label, clean, CAT_VIDEO))
            }
            val tags = video.optJSONObject("tags")
            add("Video Codec", formatCodec(video.optString("codec_name")))
            val w = video.optInt("width", 0).takeIf { it > 0 } ?: video.optString("width").toIntOrNull() ?: 0
            val h = video.optInt("height", 0).takeIf { it > 0 } ?: video.optString("height").toIntOrNull() ?: 0
            add("Resolution", formatResolution(w, h))
            val profile = cleanValue(video.optString("profile"))
            val level = cleanValue(video.optString("level")).takeIf { !isZeroNumber(it) && it != "-99" }.orEmpty()
            add("Profile / Level", listOfNotNull(profile.takeIf { it.isNotBlank() }, level.takeIf { it.isNotBlank() }?.let { "L$it" }).joinToString(" · "))
            add("Pixel Format", cleanValue(video.optString("pix_fmt")))
            val fps = firstNonBlank(video.optString("avg_frame_rate"), video.optString("r_frame_rate"))
            add("Frame Rate", formatFrameRate(fps))
            val vBitrate = firstNonBlank(video.optString("bit_rate"), tags?.optString("BPS"))
            add("Video Bitrate", formatBitrate(vBitrate, isKbps = false))
            add("Aspect Ratio", cleanValue(video.optString("display_aspect_ratio")))
            val colorParts = listOfNotNull(
                cleanValue(video.optString("color_space")).takeIf { it.isNotBlank() && it != "unknown" },
                cleanValue(video.optString("color_transfer")).takeIf { it.isNotBlank() && it != "unknown" },
                cleanValue(video.optString("color_primaries")).takeIf { it.isNotBlank() && it != "unknown" }
            ).distinct()
            add("Color / HDR", colorParts.joinToString(" · "))
            add("Video Duration", formatDurationSecs(video.optString("duration")))
            val consumed = setOf(
                "codec_name", "codec_long_name", "width", "height", "coded_width", "coded_height",
                "profile", "level", "pix_fmt", "avg_frame_rate", "r_frame_rate", "bit_rate",
                "display_aspect_ratio", "color_space", "color_transfer", "color_primaries",
                "duration", "tags", "disposition", "index", "codec_type", "codec_tag", "codec_tag_string"
            )
            extractDynamicMetadata(video, consumed, CAT_VIDEO, target, seenKeys)
        }

        private fun appendAudioMetadata(
            audio: JSONObject?,
            target: MutableList<MetadataItem>,
            seenKeys: MutableSet<String>
        ) {
            if (audio == null) return
            fun add(label: String, value: String?) {
                val clean = cleanValue(value)
                if (clean.isBlank()) return
                val key = "${CAT_AUDIO.lowercase(Locale.US)}|${label.lowercase(Locale.US)}"
                if (seenKeys.add(key)) target.add(MetadataItem(label, clean, CAT_AUDIO))
            }
            val tags = audio.optJSONObject("tags")
            add("Audio Codec", formatCodec(audio.optString("codec_name")))
            val channels = audio.optInt("channels", 0).takeIf { it > 0 } ?: audio.optString("channels").toIntOrNull() ?: 0
            val layout = cleanValue(audio.optString("channel_layout"))
            val channelLabel = when {
                channels > 0 && layout.isNotBlank() -> "$channels ch ($layout)"
                channels > 0 -> "$channels ch"
                layout.isNotBlank() -> layout
                else -> ""
            }
            add("Channels", channelLabel)
            add("Sample Rate", formatSampleRate(audio.optString("sample_rate")))
            val aBitrate = firstNonBlank(audio.optString("bit_rate"), tags?.optString("BPS"))
            add("Audio Bitrate", formatBitrate(aBitrate, isKbps = false))
            val lang = firstNonBlank(tags?.optString("language"), audio.optString("language"))
            add("Language", lang.takeIf { it.isNotBlank() }?.uppercase(Locale.US))
            add("Track Title", tags?.optString("title"))
            val consumed = setOf(
                "codec_name", "codec_long_name", "channels", "channel_layout", "sample_rate",
                "bit_rate", "language", "tags", "disposition", "index", "codec_type", "codec_tag", "codec_tag_string"
            )
            extractDynamicMetadata(audio, consumed, CAT_AUDIO, target, seenKeys)
        }

        private fun appendSubtitlesMetadata(
            subtitlesRaw: Any?,
            target: MutableList<MetadataItem>,
            seenKeys: MutableSet<String>
        ) {
            if (subtitlesRaw == null || subtitlesRaw === JSONObject.NULL) return
            val label = when (subtitlesRaw) {
                is JSONArray -> {
                    if (subtitlesRaw.length() == 0) "" else {
                        val langs = mutableListOf<String>()
                        for (i in 0 until minOf(subtitlesRaw.length(), 12)) {
                            val item = subtitlesRaw.opt(i)
                            val entry = when (item) {
                                is JSONObject -> firstNonBlank(
                                    item.optJSONObject("tags")?.optString("language"),
                                    item.optString("language"),
                                    item.optString("title"),
                                    item.optString("lang")
                                )
                                else -> cleanValue(item)
                            }
                            if (entry.isNotBlank()) langs.add(entry.uppercase(Locale.US))
                        }
                        if (langs.isNotEmpty()) "${subtitlesRaw.length()} (${langs.distinct().joinToString(", ")})"
                        else "${subtitlesRaw.length()} tracks"
                    }
                }
                else -> cleanValue(subtitlesRaw)
            }
            if (label.isNotBlank()) {
                val key = "${CAT_AUDIO.lowercase(Locale.US)}|subtitles"
                if (seenKeys.add(key)) {
                    target.add(MetadataItem("Provider Subtitles", label, CAT_AUDIO))
                }
            }
        }

        private fun extractDynamicMetadata(
            obj: JSONObject,
            consumedKeys: Set<String>,
            category: String,
            target: MutableList<MetadataItem>,
            seenKeys: MutableSet<String>,
            prefix: String = "",
            depth: Int = 0
        ) {
            if (depth > 2 || target.size >= MAX_DYNAMIC_ITEMS + 30) return
            val consumedLower = consumedKeys.map { it.lowercase(Locale.US) }.toSet()
            val keys = obj.keys()
            var addedCount = 0
            while (keys.hasNext() && addedCount < MAX_DYNAMIC_ITEMS) {
                val rawKey = keys.next()
                val lowerKey = rawKey.lowercase(Locale.US)
                if (lowerKey in consumedLower || isSensitiveOrExcluded(rawKey)) continue
                val value = obj.opt(rawKey) ?: continue
                if (value === JSONObject.NULL) continue
                val label = if (prefix.isBlank()) formatKeyLabel(rawKey) else "$prefix · ${formatKeyLabel(rawKey)}"
                when (value) {
                    is JSONObject -> {
                        if (depth < 1 && value.length() > 0) {
                            extractDynamicMetadata(value, emptySet(), category, target, seenKeys, label, depth + 1)
                        }
                    }
                    is JSONArray -> {
                        if (value.length() > 0) {
                            val items = mutableListOf<String>()
                            for (i in 0 until minOf(value.length(), 10)) {
                                val el = value.opt(i)
                                if (el is JSONObject) continue
                                val cleanEl = cleanValue(el)
                                if (cleanEl.isNotBlank()) items.add(cleanEl)
                            }
                            if (items.isNotEmpty()) {
                                val joined = cleanValue(items.joinToString(", "))
                                val dedup = "${category.lowercase(Locale.US)}|${label.lowercase(Locale.US)}"
                                if (joined.isNotBlank() && seenKeys.add(dedup)) {
                                    target.add(MetadataItem(label, joined, category))
                                    addedCount++
                                }
                            }
                        }
                    }
                    else -> {
                        val clean = cleanValue(value)
                        val dedup = "${category.lowercase(Locale.US)}|${label.lowercase(Locale.US)}"
                        if (clean.isNotBlank() && seenKeys.add(dedup)) {
                            target.add(MetadataItem(label, clean, category))
                            addedCount++
                        }
                    }
                }
            }
        }

        fun detectQualityTag(name: String): String {
            val upper = name.uppercase(Locale.US)
            return when {
                upper.contains("4K") || upper.contains("UHD") || upper.contains("2160") -> "4K"
                upper.contains("FHD") || upper.contains("1080") -> "FHD"
                upper.contains("HD") || upper.contains("720") -> "HD"
                upper.contains("SD") -> "SD"
                else -> ""
            }
        }
    }
}
