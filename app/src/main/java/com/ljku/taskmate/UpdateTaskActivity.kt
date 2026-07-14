package com.ljku.taskmate

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.firebase.database.FirebaseDatabase
import com.ljku.taskmate.databinding.ActivityUpdateTaskBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class UpdateTaskActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUpdateTaskBinding
    private var taskId: Int = 0
    private var isCompleted: Boolean = false
    private val calendar = Calendar.getInstance()
    private val firebaseDb = FirebaseDatabase.getInstance().getReference("tasks")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUpdateTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Setup Toolbar
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        binding.toolbar.setNavigationOnClickListener { onBackPressed() }

        taskId = intent.getIntExtra("TASK_ID", 0)
        isCompleted = intent.getBooleanExtra("TASK_IS_COMPLETED", false)
        val dueTime = intent.getLongExtra("TASK_DUE_TIME", System.currentTimeMillis())
        calendar.timeInMillis = dueTime

        binding.etTitle.setText(intent.getStringExtra("TASK_TITLE"))
        binding.etDescription.setText(intent.getStringExtra("TASK_DESCRIPTION"))
        updateDateTimeDisplay()

        when (intent.getIntExtra("TASK_PRIORITY", 2)) {
            1 -> binding.rbHigh.isChecked = true
            2 -> binding.rbMedium.isChecked = true
            3 -> binding.rbLow.isChecked = true
        }

        binding.btnDatePicker.setOnClickListener { showDatePicker() }
        binding.btnTimePicker.setOnClickListener { showTimePicker() }
        binding.btnUpdate.setOnClickListener { updateTask() }
    }

    private fun showDatePicker() {
        DatePickerDialog(this, { _, year, month, day ->
            calendar.set(Calendar.YEAR, year)
            calendar.set(Calendar.MONTH, month)
            calendar.set(Calendar.DAY_OF_MONTH, day)
            updateDateTimeDisplay()
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun showTimePicker() {
        TimePickerDialog(this, { _, hour, minute ->
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, minute)
            updateDateTimeDisplay()
        }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), false).show()
    }

    private fun updateDateTimeDisplay() {
        val sdf = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
        binding.tvSelectedDateTime.text = sdf.format(calendar.time)
    }

    private fun updateTask() {
        val title = binding.etTitle.text.toString().trim()
        if (title.isEmpty()) {
            binding.etTitle.error = "Title required"
            return
        }

        val priority = when (binding.rgPriority.checkedRadioButtonId) {
            R.id.rbHigh -> 1
            R.id.rbMedium -> 2
            R.id.rbLow -> 3
            else -> 2
        }

        val updatedTask = TaskEntity(
            id = taskId,
            title = title,
            description = binding.etDescription.text.toString().trim(),
            dueTime = calendar.timeInMillis,
            priority = priority,
            isCompleted = isCompleted
        )

        lifecycleScope.launch {
            // Update Local
            withContext(Dispatchers.IO) {
                AppDatabase.getDatabase(applicationContext).taskDao().updateTask(updatedTask)
            }
            
            // Update Cloud
            firebaseDb.child(taskId.toString()).setValue(updatedTask)
                .addOnSuccessListener {
                    Toast.makeText(this@UpdateTaskActivity, "Task Updated & Synced", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .addOnFailureListener {
                    Toast.makeText(this@UpdateTaskActivity, "Local Updated, Cloud Sync Failed", Toast.LENGTH_SHORT).show()
                    finish()
                }
        }
    }
}
