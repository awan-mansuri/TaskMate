package com.ljku.taskmate

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.database.FirebaseDatabase
import com.ljku.taskmate.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var taskAdapter: TaskAdapter
    private val firebaseDb = FirebaseDatabase.getInstance().getReference("tasks")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.hide()

        setupRecyclerView()
        setupSearch()
        setupFilters()

        binding.fabAddTask.setOnClickListener {
            startActivity(Intent(this, AddTaskActivity::class.java))
        }

        binding.btnDeleteAll.setOnClickListener {
            showDeleteAllConfirmation()
        }
    }

    override fun onResume() {
        super.onResume()
        loadTasks()
    }

    private fun setupRecyclerView() {
        taskAdapter = TaskAdapter(
            tasks = emptyList(),
            onUpdate = { task ->
                lifecycleScope.launch(Dispatchers.IO) {
                    AppDatabase.getDatabase(applicationContext).taskDao().updateTask(task)
                    // Sync Update to Firebase
                    firebaseDb.child(task.id.toString()).setValue(task)
                        .addOnFailureListener {
                            lifecycleScope.launch(Dispatchers.Main) {
                                Toast.makeText(this@MainActivity, "Firebase Update Failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    loadTasks()
                }
            },
            onDelete = { task ->
                lifecycleScope.launch(Dispatchers.IO) {
                    AppDatabase.getDatabase(applicationContext).taskDao().deleteTask(task)
                    // Sync Delete to Firebase
                    firebaseDb.child(task.id.toString()).removeValue()
                        .addOnSuccessListener {
                            lifecycleScope.launch(Dispatchers.Main) {
                                Toast.makeText(this@MainActivity, "Deleted from Cloud", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .addOnFailureListener {
                            lifecycleScope.launch(Dispatchers.Main) {
                                Toast.makeText(this@MainActivity, "Cloud Delete Failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    loadTasks()
                }
            },
            onClick = { task ->
                val intent = Intent(this, UpdateTaskActivity::class.java).apply {
                    putExtra("TASK_ID", task.id)
                    putExtra("TASK_TITLE", task.title)
                    putExtra("TASK_DESCRIPTION", task.description)
                    putExtra("TASK_DUE_TIME", task.dueTime)
                    putExtra("TASK_PRIORITY", task.priority)
                    putExtra("TASK_IS_COMPLETED", task.isCompleted)
                }
                startActivity(intent)
            }
        )

        binding.rvTasks.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = taskAdapter
        }
    }

    private fun setupSearch() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                searchTasks(query)
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                searchTasks(newText)
                return true
            }
        })
    }

    private fun setupFilters() {
        binding.chipGroupFilters.setOnCheckedChangeListener { _, checkedId ->
            loadTasksByFilter(checkedId)
        }
    }

    private fun loadTasks() {
        val checkedId = binding.chipGroupFilters.checkedChipId
        loadTasksByFilter(checkedId)
    }

    private fun loadTasksByFilter(checkedId: Int) {
        lifecycleScope.launch {
            val tasks = withContext(Dispatchers.IO) {
                val dao = AppDatabase.getDatabase(applicationContext).taskDao()
                when (checkedId) {
                    R.id.chipHigh -> dao.getTasksByPriority(1)
                    R.id.chipCompleted -> dao.getTasksByCompletion(true)
                    R.id.chipPending -> dao.getTasksByCompletion(false)
                    else -> dao.getAllTasksOrderedByDueTime()
                }
            }
            updateUI(tasks)
        }
    }

    private fun searchTasks(query: String?) {
        val searchQuery = query ?: ""
        lifecycleScope.launch {
            val tasks = withContext(Dispatchers.IO) {
                AppDatabase.getDatabase(applicationContext).taskDao().searchTasks(searchQuery)
            }
            updateUI(tasks)
        }
    }

    private fun updateUI(tasks: List<TaskEntity>) {
        if (tasks.isEmpty()) {
            binding.tvEmptyState.visibility = View.VISIBLE
            binding.rvTasks.visibility = View.GONE
        } else {
            binding.tvEmptyState.visibility = View.GONE
            binding.rvTasks.visibility = View.VISIBLE
            taskAdapter.updateData(tasks)
        }
    }

    private fun showDeleteAllConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("Clear All Tasks")
            .setMessage("Are you sure you want to delete all tasks? This cannot be undone.")
            .setPositiveButton("Delete All") { _, _ ->
                lifecycleScope.launch(Dispatchers.IO) {
                    AppDatabase.getDatabase(applicationContext).taskDao().deleteAllTasks()
                    // Sync Bulk Delete to Firebase
                    firebaseDb.removeValue()
                    loadTasks()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
