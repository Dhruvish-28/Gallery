package com.gallery.app.data.db

import android.content.Context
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

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long,
    val coverMediaId: Long? = null,
)

@Entity(tableName = "album_items", primaryKeys = ["albumId", "mediaId"])
data class AlbumItemCrossRef(
    val albumId: Long,
    val mediaId: Long,
    val addedAtMs: Long,
)

@Entity(tableName = "favorite_fallback")
data class FavoriteFallbackEntity(
    @PrimaryKey val mediaId: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "trash_fallback")
data class TrashFallbackEntity(
    @PrimaryKey val mediaId: Long,
    val originalPath: String,
    val trashFilePath: String,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val sizeBytes: Long,
    val trashedAtMs: Long,
    val expiresAtMs: Long,
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val lastUsedMs: Long,
)

@Dao
interface GalleryMetaDao {
    @Query("SELECT mediaId FROM favorite_fallback")
    fun observeFavoriteIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setFavorite(entity: FavoriteFallbackEntity)

    @Query("DELETE FROM favorite_fallback WHERE mediaId = :mediaId")
    suspend fun removeFavorite(mediaId: Long)

    @Query("SELECT mediaId FROM trash_fallback")
    fun observeTrashedIds(): Flow<List<Long>>

    @Query("SELECT * FROM trash_fallback ORDER BY trashedAtMs DESC")
    fun observeTrashEntries(): Flow<List<TrashFallbackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrashEntry(entity: TrashFallbackEntity)

    @Query("DELETE FROM trash_fallback WHERE mediaId = :mediaId")
    suspend fun removeTrashEntry(mediaId: Long)

    @Query("SELECT * FROM albums ORDER BY createdAtMs DESC")
    fun observeAlbums(): Flow<List<AlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Query("UPDATE albums SET name = :name WHERE id = :albumId")
    suspend fun renameAlbum(albumId: Long, name: String)

    @Query("DELETE FROM albums WHERE id = :albumId")
    suspend fun deleteAlbum(albumId: Long)

    @Query("DELETE FROM album_items WHERE albumId = :albumId")
    suspend fun deleteAlbumItems(albumId: Long)

    @Query("SELECT * FROM album_items")
    fun observeAllAlbumCrossRefs(): Flow<List<AlbumItemCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addItemToAlbum(ref: AlbumItemCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addItemsToAlbum(refs: List<AlbumItemCrossRef>)

    @Query("DELETE FROM album_items WHERE albumId = :albumId AND mediaId = :mediaId")
    suspend fun removeItemFromAlbum(albumId: Long, mediaId: Long)

    @Query("DELETE FROM trash_fallback WHERE expiresAtMs <= :nowMs")
    suspend fun purgeExpiredTrash(nowMs: Long): Int

    @Query("SELECT * FROM trash_fallback WHERE expiresAtMs <= :nowMs")
    suspend fun getExpiredTrashEntries(nowMs: Long): List<TrashFallbackEntity>

    @Query("DELETE FROM trash_fallback")
    suspend fun clearAllTrashEntries()

    @Query("SELECT * FROM recent_searches ORDER BY lastUsedMs DESC LIMIT 12")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentSearch(entity: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE query = :query")
    suspend fun deleteRecentSearch(query: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clearRecentSearches()
}

@Database(
    entities = [
        AlbumEntity::class,
        AlbumItemCrossRef::class,
        FavoriteFallbackEntity::class,
        TrashFallbackEntity::class,
        RecentSearchEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class GalleryDatabase : RoomDatabase() {
    abstract fun metaDao(): GalleryMetaDao

    companion object {
        @Volatile
        private var instance: GalleryDatabase? = null

        fun getInstance(context: Context): GalleryDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GalleryDatabase::class.java,
                    "gallery.db",
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
