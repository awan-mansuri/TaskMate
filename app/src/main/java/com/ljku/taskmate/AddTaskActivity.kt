package com.ljku.taskmate

import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.firebase.database.FirebaseDatabase
import com.ljku.taskmate.databinding.ActivityAddTaskBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class AddTaskActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddTaskBinding
    private val calendar = Calendar.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        binding.toolbar.setNavigationOnClickListener { onBackPressed() }

        binding.btnDatePicker.setOnClickListener { showDatePicker() }
        binding.btnTimePicker.setOnClickListener { showTimePicker() }
        binding.btnSaveTask.setOnClickListener { saveTask() }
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
        binding.tvSelectedDateTime.text = "Due: ${sdf.format(calendar.time)}"
        binding.tvSelectedDateTime.setTextColor(android.graphics.Color.BLACK)
    }

    private fun saveTask() {
        val title = binding.etTitle.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()

        if (title.isEmpty()) {
            binding.etTitle.error = "Title is required"
            return
        }

        val priority = when (binding.rgPriority.checkedRadioButtonId) {
            R.id.rbHigh -> 1
            R.id.rbMedium -> 2
            R.id.rbLow -> 3
            else -> 2
        }

        val task = TaskEntity(
            title = title,
            description = description,
            dueTime = calendar.timeInMillis,
            priority = priority
        )

        lifecycleScope.launch {
            // Save to Local Room Database
            val localId = withContext(Dispatchers.IO) {
                AppDatabase.getDatabase(applicationContext).taskDao().insertTask(task)
            }
            
            val taskWithId = task.copy(id = localId.toInt())

            // Sync to Firebase Realtime Database
            syncToFirebase(taskWithId)

            scheduleNotification(taskWithId)
            Toast.makeText(this@AddTaskActivity, "Task Saved & Synced", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun syncToFirebase(task: TaskEntity) {
        val database = FirebaseDatabase.getInstance().getReference("tasks")
        database.child(task.id.toString()).setValue(task)
            .addOnFailureListener {
                Toast.makeText(this, "Firebase Sync Failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun scheduleNotification(task: TaskEntity) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!alarmManager.canScheduleExactAlarms()) {
                scheduleInexactNotification(task)
                return
            }
        }

        try {
            val intent = Intent(this, NotificationReceiver::class.java).apply {
                putExtra("title", "Task Due: ${task.title}")
                putExtra("message", task.description.ifEmpty { "Your task is due now!" })
                putExtra("taskId", task.id)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                this, task.id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (task.dueTime > System.currentTimeMillis()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    task.dueTime,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            scheduleInexactNotification(task)
        }
    }

    private fun scheduleInexactNotification(task: TaskEntity) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, NotificationReceiver::class.java).apply {
            putExtra("title", "Task Due: ${task.title}")
            putExtra("message", task.description.ifEmpty { "Your task is due now!" })
            putExtra("taskId", task.id)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            this, task.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (task.dueTime > System.currentTimeMillis()) {
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                task.dueTime,
                pendingIntent
            )
        }
    }
}
