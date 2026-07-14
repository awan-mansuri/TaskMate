package com.ljku.taskmate

import androidx.room.*

@Dao
interface TaskDao {

    @Insert
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Query("SELECT * FROM tasks ORDER BY dueTime ASC")
    suspend fun getAllTasksOrderedByDueTime(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE title LIKE '%' || :searchQuery || '%' OR description LIKE '%' || :searchQuery || '%' ORDER BY dueTime ASC")
    suspend fun searchTasks(searchQuery: String): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE priority = :priority ORDER BY dueTime ASC")
    suspend fun getTasksByPriority(priority: Int): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE isCompleted = :isCompleted ORDER BY dueTime ASC")
    suspend fun getTasksByCompletion(isCompleted: Boolean): List<TaskEntity>
}
