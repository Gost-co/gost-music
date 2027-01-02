package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AudioSource
import com.example.data.model.HistoryItem
import com.example.data.model.Playlist
import com.example.data.model.Track
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val streamUrl: String,
    val durationMs: Long,
    val source: String,
    val codec: String,
    val bitrateKbps: Int,
    val genre: String,
    val isLiked: Boolean,
    val localPath: String?,
    val externalUrl: String,
    val addedAt: Long = System.currentTimeMillis(),
) {
    fun toDomain(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = durationMs,
        source = runCatching { AudioSource.valueOf(source) }.getOrDefault(AudioSource.ITUNES),
        codec = codec,
        bitrateKbps = bitrateKbps,
        genre = genre,
        isLiked = isLiked,
        localPath = localPath,
        externalUrl = externalUrl,
    )

    companion object {
        fun fromDomain(track: Track): TrackEntity = TrackEntity(
            id = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            artworkUrl = track.artworkUrl,
            streamUrl = track.streamUrl,
            durationMs = track.durationMs,
            source = track.source.name,
            codec = track.codec,
            bitrateKbps = track.bitrateKbps,
            genre = track.genre,
            isLiked = track.isLiked,
            localPath = track.localPath,
            externalUrl = track.externalUrl,
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val origin: String,
    val artworkUrl: String,
    val createdAt: Long = System.currentTimeMillis(),
    val sourceUrl: String = "",
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackId"])
data class PlaylistTrackCrossRef(
    val playlistId: String,
    val trackId: String,
    val position: Int,
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val trackId: String,
    val playedAt: Long,
    val playCount: Int,
)

@Entity(
    tableName = "play_events",
    indices = [
        Index(value = ["playedAt"]),
        Index(value = ["trackId"]),
    ],
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: String,
    val playedAt: Long,
)

data class WeeklyTrackCount(
    val trackId: String,
    val weeklyPlays: Int,
)

data class HistoryWithTrack(
    @Embedded val track: TrackEntity,
    val playedAt: Long,
    val playCount: Int,
) {
    fun toDomain(): HistoryItem = HistoryItem(
        track = track.toDomain(),
        playedAt = playedAt,
        playCount = playCount,
    )
}

data class PlaylistWithCount(
    val id: String,
    val name: String,
    val description: String,
    val origin: String,
    val artworkUrl: String,
    val createdAt: Long,
    val sourceUrl: String,
    val trackCount: Int,
) {
    fun toDomain(): Playlist = Playlist(
        id = id,
        name = name,
        description = description,
        origin = origin,
        artworkUrl = artworkUrl,
        trackCount = trackCount,
        createdAt = createdAt,
        sourceUrl = sourceUrl,
    )
}

@Dao
interface GostDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: TrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    // Batch lookup eliminates N+1 queries on Home and Search refreshes
    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getTracksByIds(ids: List<String>): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE isLiked = 1 ORDER BY addedAt DESC")
    fun observeLikedTracks(): Flow<List<TrackEntity>>

    @Query("SELECT id FROM tracks WHERE isLiked = 1")
    fun observeLikedIds(): Flow<List<String>>

    @Query("UPDATE tracks SET isLiked = :liked WHERE id = :trackId")
    suspend fun setLiked(trackId: String, liked: Boolean)

    @Query("SELECT * FROM tracks WHERE localPath IS NOT NULL AND localPath != '' ORDER BY addedAt DESC")
    fun observeOfflineTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE source = 'LOCAL' ORDER BY addedAt DESC")
    fun observeLocalTracks(): Flow<List<TrackEntity>>

    @Query("UPDATE tracks SET localPath = :localPath WHERE id = :trackId")
    suspend fun updateLocalPath(trackId: String, localPath: String?)

    @Query("UPDATE tracks SET localPath = NULL WHERE source != 'LOCAL'")
    suspend fun clearAllDownloadedPaths()

    @Query("SELECT * FROM tracks ORDER BY addedAt DESC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET name = :name, description = :description WHERE id = :playlistId")
    suspend fun updatePlaylistMeta(playlistId: String, name: String, description: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: String)

    /** Deletes a playlist and its track links atomically. */
    @Transaction
    suspend fun deletePlaylistWithTracks(playlistId: String) {
        clearPlaylistTracks(playlistId)
        deletePlaylist(playlistId)
    }

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylistById(playlistId: String): PlaylistEntity?

    @Query(
        """
        SELECT p.id, p.name, p.description, p.origin, p.artworkUrl, p.createdAt, p.sourceUrl,
               COUNT(pt.trackId) AS trackCount
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId
        GROUP BY p.id
        ORDER BY p.createdAt DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistWithCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(crossRef: PlaylistTrackCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(refs: List<PlaylistTrackCrossRef>)

    @Transaction
    suspend fun replacePlaylistTracks(playlistId: String, tracks: List<TrackEntity>) {
        upsertTracks(tracks)
        clearPlaylistTracks(playlistId)
        insertPlaylistTracks(tracks.mapIndexed { idx, t -> PlaylistTrackCrossRef(playlistId, t.id, idx) })
    }

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPlaylistPosition(playlistId: String): Int

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    fun observePlaylistTracks(playlistId: String): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    suspend fun getPlaylistTracksOnce(playlistId: String): List<TrackEntity>

    /** Playlists that currently reference [trackId] — used when a track is swapped for another source. */
    @Query("SELECT playlistId FROM playlist_tracks WHERE trackId = :trackId")
    suspend fun getPlaylistIdsContaining(trackId: String): List<String>

    @Query("SELECT * FROM history WHERE trackId = :trackId LIMIT 1")
    suspend fun getHistoryEntry(trackId: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: HistoryEntity)

    @Query(
        """
        SELECT t.*, h.playedAt, h.playCount
        FROM history h
        INNER JOIN tracks t ON h.trackId = t.id
        ORDER BY h.playedAt DESC
        LIMIT 80
        """
    )
    fun observeHistory(): Flow<List<HistoryWithTrack>>

    @Query("SELECT COALESCE(SUM(playCount), 0) FROM history")
    fun observeTotalScrobbles(): Flow<Int>

    @Query("DELETE FROM history")
    suspend fun clearHistory()

    @Insert
    suspend fun insertPlayEvent(event: PlayEventEntity)

    @Query(
        """
        SELECT trackId, COUNT(*) AS weeklyPlays
        FROM play_events
        WHERE playedAt >= :sinceMs
        GROUP BY trackId
        ORDER BY weeklyPlays DESC
        """
    )
    fun observeWeeklyPlayCounts(sinceMs: Long): Flow<List<WeeklyTrackCount>>

    @Query("SELECT COUNT(*) FROM play_events WHERE playedAt >= :sinceMs")
    fun observeWeeklyPlayTotal(sinceMs: Long): Flow<Int>
}

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        HistoryEntity::class,
        PlayEventEntity::class,
    ],
    version = 3,
    // Schemas are exported to app/schemas/ (see ksp arg in app/build.gradle.kts) and committed.
    // They are the input for migration tests: without them a schema change cannot be reviewed or
    // verified, and the only recovery path would be wiping the user's library.
    exportSchema = true,
)
abstract class GostDatabase : RoomDatabase() {
    abstract fun gostDao(): GostDao

    companion object {
        @Volatile
        private var instance: GostDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `play_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `playedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_events_playedAt` ON `play_events` (`playedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_events_trackId` ON `play_events` (`trackId`)")
            }
        }

        /**
         * No `fallbackToDestructiveMigration()` on purpose: Room's default for an unmigrated (or
         * downgraded) version change is to throw, which is strictly better than the previous
         * behaviour of silently deleting every playlist, like and history row. Every version bump
         * therefore needs an explicit Migration, a committed schema JSON in app/schemas/, and a
         * migration test.
         *
         * Only 2 -> 3 is registered because that is the only upgrade path that can occur in the
         * wild: the last published APK (v1.1.1 / versionCode 4) already shipped schema version 3, so
         * no installed build has version 1 or 2. If a pre-1.1.1 debug build ever has to be supported,
         * add MIGRATION_1_2 here — it cannot be written from this repository alone, because the
         * version-1 schema was never exported.
         */
        fun getInstance(context: Context): GostDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GostDatabase::class.java,
                    "gost_music.db",
                )
                    .addMigrations(MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
    }
}
