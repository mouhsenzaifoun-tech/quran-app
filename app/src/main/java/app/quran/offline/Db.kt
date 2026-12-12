package app.quran.offline

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Bookmark(@PrimaryKey val verseKey: String, val createdAt: Long)
@Entity data class ReadingState(@PrimaryKey val id: Int = 1, val verseKey: String)

@Dao interface QuranDao {
    @Query("SELECT * FROM Bookmark ORDER BY createdAt DESC") fun bookmarks(): Flow<List<Bookmark>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addBookmark(b: Bookmark)
    @Query("DELETE FROM Bookmark WHERE verseKey = :k") suspend fun removeBookmark(k: String)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveState(s: ReadingState)
    @Query("SELECT * FROM ReadingState WHERE id = 1") suspend fun state(): ReadingState?
}

@Database(entities = [Bookmark::class, ReadingState::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): QuranDao
    companion object {
        fun get(ctx: Context) =
            Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "quran.db").build()
    }
}
