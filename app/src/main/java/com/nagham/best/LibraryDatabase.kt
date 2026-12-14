package com.nagham.best

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.MediaStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.IOException
import java.util.UUID

@Entity(tableName = "audio_tracks")
data class AudioTrack(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val positionMs: Long = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val trashed: Boolean = false,
    val trashReason: String? = null,
)

@Entity(tableName = "app_settings")
data class AppSetting(
    @PrimaryKey val key: String,
    val value: String,
)

@Dao
interface LibraryDao {
    @Query("SELECT * FROM audio_tracks WHERE trashed = 0 ORDER BY addedAt DESC")
    fun library(): Flow<List<AudioTrack>>

    @Query("SELECT * FROM audio_tracks WHERE trashed = 1 ORDER BY addedAt DESC")
    fun trash(): Flow<List<AudioTrack>>

    @Query("SELECT * FROM audio_tracks WHERE id = :id LIMIT 1")
    suspend fun find(id: String): AudioTrack?

    @Query("SELECT * FROM audio_tracks")
    suspend fun all(): List<AudioTrack>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(track: AudioTrack)

    @Query("UPDATE audio_tracks SET positionMs = :position WHERE id = :id")
    suspend fun updatePosition(id: String, position: Long)

    @Query("UPDATE audio_tracks SET trashed = :trashed, trashReason = :reason WHERE id = :id")
    suspend fun setTrashed(id: String, trashed: Boolean, reason: String?)

    @Query("DELETE FROM audio_tracks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM app_settings WHERE `key` = :key LIMIT 1")
    fun setting(key: String): Flow<AppSetting?>

    @Query("SELECT * FROM app_settings WHERE `key` = :key LIMIT 1")
    suspend fun getSetting(key: String): AppSetting?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSetting(setting: AppSetting)
}

@Database(entities = [AudioTrack::class, AppSetting::class], version = 1, exportSchema = false)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile private var instance: LibraryDatabase? = null

        fun get(context: Context): LibraryDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                LibraryDatabase::class.java,
                "nagham-library.db",
            ).build().also { instance = it }
        }
    }
}

class LibraryRepository(
    private val context: Context,
    val dao: LibraryDao,
) {
    private val resolver: ContentResolver = context.contentResolver

    suspend fun importDeviceAudio(): Int {
        val files = mutableListOf<Triple<Uri, String, Long>>()
        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(
                MediaStore.Audio.Media._ID,
                OpenableColumns.DISPLAY_NAME,
                MediaStore.Audio.Media.SIZE,
            ),
            null,
            null,
            "${MediaStore.Audio.Media.TITLE} ASC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    cursor.getLong(idColumn),
                )
                val name = cursor.getString(nameColumn) ?: "مقطع صوتي"
                files += Triple(uri, name, cursor.getLong(sizeColumn))
            }
        } ?: throw IOException("تعذر قراءة مكتبة الصوت على الجهاز")

        val knownTracks = dao.all().toMutableList()
        var imported = 0
        files.forEach { (uri, name, size) ->
            val normalizedName = normalize(name)
            val alreadyImported = knownTracks.any { existing ->
                normalize(existing.title) == normalizedName ||
                    (size >= 0 && existing.sizeBytes == size &&
                        existing.title.equals(name, ignoreCase = true))
            }
            if (!alreadyImported) {
                val (track, duplicate) = import(uri, name)
                knownTracks += track
                if (!duplicate) imported++
            }
        }
        return imported
    }

    suspend fun import(uri: Uri, displayName: String?): Pair<AudioTrack, Boolean> {
        val sourceName = displayName ?: queryDisplayName(uri) ?: "مقطع صوتي"
        val id = UUID.randomUUID().toString()
        val extension = sourceName.substringAfterLast('.', "audio").take(8)
            .filter { it.isLetterOrDigit() }.ifBlank { "audio" }
        val mediaDirectory = File(context.filesDir, "media").apply { mkdirs() }
        val destination = File(mediaDirectory, "$id.$extension")
        val size = resolver.openInputStream(uri)?.use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
            destination.length()
        } ?: throw IOException("تعذر فتح الملف الصوتي المحدد")

        val retriever = MediaMetadataRetriever()
        val duration = try {
            retriever.setDataSource(destination.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
        val normalized = normalize(sourceName)
        val duplicate = dao.all().any { existing ->
            existing.filePath != destination.absolutePath &&
                (normalize(existing.title) == normalized ||
                    (existing.sizeBytes == size && existing.title.equals(sourceName, true)))
        }
        val track = AudioTrack(
            id = id,
            title = sourceName.substringBeforeLast('.', sourceName),
            filePath = destination.absolutePath,
            sizeBytes = size,
            durationMs = duration,
            trashed = duplicate,
            trashReason = if (duplicate) "نسخة مكررة تم اكتشافها عند الاستيراد" else null,
        )
        dao.insert(track)
        return track to duplicate
    }

    suspend fun deletePermanently(track: AudioTrack) {
        File(track.filePath).delete()
        dao.delete(track.id)
    }

    suspend fun removeDuplicates() {
        val seen = mutableListOf<AudioTrack>()
        dao.all().filterNot { it.trashed }.sortedBy { it.addedAt }.forEach { track ->
            val duplicate = seen.any { existing ->
                normalize(existing.title) == normalize(track.title) ||
                    (existing.sizeBytes == track.sizeBytes &&
                        existing.title.equals(track.title, ignoreCase = true))
            }
            if (duplicate) dao.setTrashed(track.id, true, "نسخة مكررة تم اكتشافها عند بدء التشغيل")
            else seen += track
        }
    }

    suspend fun saveCover(uri: Uri): String {
        val directory = File(context.filesDir, "covers").apply { mkdirs() }
        val file = File(directory, "cover-${System.currentTimeMillis()}.img")
        resolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: error("تعذر فتح الصورة المحددة")
        dao.saveSetting(AppSetting("cover_path", file.absolutePath))
        return file.absolutePath
    }

    private fun queryDisplayName(uri: Uri): String? =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private fun normalize(value: String): String {
        val digits = value.map { char ->
            when (char) {
                in '٠'..'٩' -> '0' + (char - '٠')
                in '۰'..'۹' -> '0' + (char - '۰')
                else -> char.lowercaseChar()
            }
        }.joinToString("")
        return digits.substringBeforeLast('.')
            .replace(Regex("""(?:\s*\(\d+\)|\s*-\s*copy|\s+copy|\s+\d+)$"""), "")
            .replace(Regex("""[\s_-]+"""), "")
    }
}

class NaghamApplication : android.app.Application() {
    val database by lazy { LibraryDatabase.get(this) }
    val repository by lazy { LibraryRepository(this, database.libraryDao()) }
}
