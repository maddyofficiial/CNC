package com.example.data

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
import com.example.cad.CadDocument
import com.example.cad.CadSerializer
import com.example.diagrams.DiagramTemplates
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val projectType: String, // "CAD" or "CNC"
    val payload: String,     // JSON for CAD, raw G-code text for CNC
    val itemCount: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity): Long

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(entities = [ProjectEntity::class], version = 1, exportSchema = false)
abstract class DraftForgeDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var instance: DraftForgeDatabase? = null

        fun getInstance(context: Context): DraftForgeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DraftForgeDatabase::class.java,
                    "draftforge.db"
                ).build().also { instance = it }
            }
        }
    }
}

class ProjectRepository(private val dao: ProjectDao) {
    val allProjects: Flow<List<ProjectEntity>> = dao.observeAll()

    suspend fun seedIfEmpty() {
        if (dao.count() > 0) return
        val now = System.currentTimeMillis()
        val flange = DiagramTemplates.all.first().buildDocument()
        val bracket = DiagramTemplates.all[2].buildDocument()
        val motor = DiagramTemplates.all[4].buildDocument()

        dao.upsert(
            ProjectEntity(
                title = flange.name,
                projectType = "CAD",
                payload = CadSerializer.toJson(flange),
                itemCount = flange.entities.size,
                updatedAt = now
            )
        )
        dao.upsert(
            ProjectEntity(
                title = bracket.name,
                projectType = "CAD",
                payload = CadSerializer.toJson(bracket),
                itemCount = bracket.entities.size,
                updatedAt = now - 60_000
            )
        )
        dao.upsert(
            ProjectEntity(
                title = motor.name,
                projectType = "CAD",
                payload = CadSerializer.toJson(motor),
                itemCount = motor.entities.size,
                updatedAt = now - 120_000
            )
        )
        dao.upsert(
            ProjectEntity(
                title = "Housing Pocket Mill.nc",
                projectType = "CNC",
                payload = DiagramTemplates.sampleGCodePocket,
                itemCount = DiagramTemplates.sampleGCodePocket.lines().size,
                updatedAt = now - 180_000
            )
        )
        dao.upsert(
            ProjectEntity(
                title = "Flange PCD Drill.nc",
                projectType = "CNC",
                payload = DiagramTemplates.sampleGCodeBoltFlange,
                itemCount = DiagramTemplates.sampleGCodeBoltFlange.lines().size,
                updatedAt = now - 240_000
            )
        )
    }

    suspend fun saveCadProject(id: Long?, doc: CadDocument): Long {
        val entity = ProjectEntity(
            id = id ?: 0L,
            title = doc.name.ifBlank { "Untitled Drawing" },
            projectType = "CAD",
            payload = CadSerializer.toJson(doc),
            itemCount = doc.entities.size,
            updatedAt = System.currentTimeMillis()
        )
        return dao.upsert(entity)
    }

    suspend fun saveCncProject(id: Long?, title: String, gcode: String): Long {
        val entity = ProjectEntity(
            id = id ?: 0L,
            title = title.ifBlank { "program.nc" },
            projectType = "CNC",
            payload = gcode,
            itemCount = gcode.lines().size,
            updatedAt = System.currentTimeMillis()
        )
        return dao.upsert(entity)
    }

    suspend fun rename(id: Long, newTitle: String) {
        val existing = dao.getById(id) ?: return
        dao.upsert(existing.copy(title = newTitle.trim().ifEmpty { existing.title }, updatedAt = System.currentTimeMillis()))
    }

    suspend fun duplicate(id: Long): Long? {
        val existing = dao.getById(id) ?: return null
        return dao.upsert(existing.copy(id = 0L, title = "${existing.title} Copy", updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(id: Long) = dao.deleteById(id)
}
