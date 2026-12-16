package com.mylauncher.data.folder.service

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Relation
import androidx.room.Transaction
import androidx.sqlite.db.SupportSQLiteQuery
import com.mylauncher.data.folder.FolderInfoEntity
import com.mylauncher.data.folder.FolderItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderInfoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolderItems(items: List<FolderItemEntity>)

    @Query("SELECT * FROM Folders WHERE id = :folderId")
    @Transaction
    suspend fun getFolderWithItems(folderId: Int): FolderWithItems?

    @Query("SELECT * FROM FolderItems WHERE folderId IS NOT :folderId")
    @Transaction
    suspend fun getItems(folderId: Int): List<FolderItemEntity>

    @Query("SELECT * FROM FolderItems WHERE item_info = :key")
    suspend fun memberships(key: String): List<FolderItemEntity>

    @Query("DELETE FROM FolderItems WHERE item_info = :key")
    suspend fun removeMemberships(key: String)

    @Query("UPDATE FolderItems SET rank = :rank WHERE id = :id")
    suspend fun setRank(id: Int, rank: Int)

    @Query("UPDATE Folders SET timestamp = :now WHERE id = :id")
    suspend fun touch(id: Int, now: Long)

    @Query("UPDATE Folders SET title = :title, timestamp = :now WHERE id = :id")
    suspend fun rename(id: Int, title: String, now: Long): Int

    @Query("SELECT item_info FROM FolderItems WHERE item_info IS NOT NULL")
    suspend fun filedComponents(): List<String>

    @Transaction
    suspend fun appendUnfiled(target: Int, keys: List<String>) {
        val current = requireNotNull(getFolderWithItems(target))
        val taken = filedComponents().toSet()
        val start = (current.items.maxOfOrNull { it.rank } ?: -1) + 1
        val items = keys.distinct().filterNot { it in taken }.mapIndexed { i, key ->
            FolderItemEntity(folderId = target, rank = start + i, componentKey = key)
        }
        if (items.isNotEmpty()) {
            insertFolderItems(items)
            touch(target, System.currentTimeMillis())
        }
    }

    @Insert
    suspend fun createFolder(folder: FolderInfoEntity): Long

    @Query("SELECT COALESCE(MAX(rank), -1) + 1 FROM Folders")
    suspend fun nextFolderRank(): Int

    @Query("SELECT title FROM Folders")
    suspend fun folderNames(): List<String>

    /** Recheck membership inside the write transaction, even after a long drag or page turn. */
    @Transaction
    suspend fun groupApps(dragged: String, source: Int?, target: String, defaultTitle: String): Int? {
        if (dragged == target || memberships(target).isNotEmpty()) return null
        val old = memberships(dragged)
        if (source == null && old.isNotEmpty()) return null
        if (source != null && old.singleOrNull()?.folderId != source) return null

        val names = folderNames().toSet()
        var title = defaultTitle
        var suffix = 2
        while (title in names) title = "$defaultTitle ${suffix++}"
        val id = createFolder(FolderInfoEntity(title = title, rank = nextFolderRank())).toInt()
        if (source != null) check(move(dragged, source, null))
        insertFolderItems(
            listOf(
                FolderItemEntity(folderId = id, rank = 0, componentKey = target),
                FolderItemEntity(folderId = id, rank = 1, componentKey = dragged),
            ),
        )
        return id
    }

    // Move just this component. Never rebuild a folder from the visible (installed) subset.
    @Transaction
    suspend fun move(key: String, source: Int?, target: Int?): Boolean {
        val old = memberships(key)
        if (source != null && old.none { it.folderId == source }) return false
        if (target != null && getFolderWithItems(target) == null) return false
        if (target == null && source == null) return false
        if (old.any { it.folderId == target }) return false
        removeMemberships(key)
        val touched = old.map { it.folderId }.toMutableSet()
        if (target != null) {
            val last = getFolderWithItems(target)!!.items.maxOfOrNull { it.rank } ?: -1
            insertFolderItems(listOf(FolderItemEntity(folderId = target, rank = last + 1, componentKey = key)))
            touched.add(target)
        }
        touched.forEach { id ->
            getFolderWithItems(id)?.items?.sortedBy { it.rank }?.forEachIndexed { rank, item ->
                if (item.rank != rank) setRank(item.id, rank)
            }
            touch(id, System.currentTimeMillis())
        }
        return true
    }

    @Query("SELECT * FROM Folders ORDER BY rank, id")
    fun getAllFolders(): Flow<List<FolderInfoEntity>>

    @Transaction
    suspend fun insertFolderWithItems(folder: FolderInfoEntity, items: List<FolderItemEntity>) {
        insertFolder(folder)
        insertFolderItems(items)
    }

    @Query("DELETE FROM FolderItems WHERE folderId = :folderId")
    suspend fun deleteFolderItemsByFolderId(folderId: Int)

    @Query(
        value = """
                UPDATE Folders
                SET title = :newTitle, hide = :hide, timestamp = :timestamp
                WHERE id = :folderId
            """,
    )
    suspend fun updateFolderInfo(
        folderId: Int,
        newTitle: String,
        hide: Boolean,
        timestamp: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM Folders WHERE id = :folderId")
    suspend fun deleteFolder(folderId: Int)

    @RawQuery
    suspend fun checkpoint(supportSQLiteQuery: SupportSQLiteQuery): Int
}

data class FolderWithItems(
    @Embedded val folder: FolderInfoEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "folderId",
    )
    val items: List<FolderItemEntity>,
)
