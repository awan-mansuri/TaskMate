package com.ljku.taskmate

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) 
    val id: Int = 0,
    val title: String = "",
    val description: String = "",
    val dueTime: Long = 0,
    val priority: Int = 2,
    var isCompleted: Boolean = false
) {
    // Required for Firebase
    constructor() : this(0, "", "", 0, 2, false)
}
