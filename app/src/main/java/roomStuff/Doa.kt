package roomStuff

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity)

    @Query("SELECT * FROM document_table ORDER BY addedAt DESC")
    fun getAllDocuments(): Flow<List<DocumentEntity>>

    // ✅ DELETE ONE DOCUMENT
    @Delete
    suspend fun deleteDocument(document: DocumentEntity)

    // (optional) delete all
    @Query("DELETE FROM document_table")
    suspend fun deleteAll()
}



