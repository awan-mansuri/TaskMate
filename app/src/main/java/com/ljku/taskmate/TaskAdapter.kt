package com.ljku.taskmate

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ljku.taskmate.databinding.ItemTaskBinding
import java.text.SimpleDateFormat
import java.util.*

class TaskAdapter(
    private var tasks: List<TaskEntity>,
    private val onUpdate: (TaskEntity) -> Unit,
    private val onDelete: (TaskEntity) -> Unit,
    private val onClick: (TaskEntity) -> Unit
) : RecyclerView.Adapter<TaskAdapter.TaskViewHolder>() {

    class TaskViewHolder(val binding: ItemTaskBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = ItemTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TaskViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val task = tasks[position]
        holder.binding.apply {
            tvTitle.text = task.title
            val sdf = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
            tvDue.text = "Due: ${sdf.format(Date(task.dueTime))}"

            // Overdue check
            val isOverdue = task.dueTime < System.currentTimeMillis() && !task.isCompleted
            if (isOverdue) {
                tvDue.setTextColor(Color.RED)
                tvDue.text = "OVERDUE: ${sdf.format(Date(task.dueTime))}"
            } else {
                tvDue.setTextColor(Color.parseColor("#757575"))
            }

            // Completion state
            cbCompleted.setOnCheckedChangeListener(null)
            cbCompleted.isChecked = task.isCompleted
            if (task.isCompleted) {
                tvTitle.paintFlags = tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                tvTitle.setTextColor(Color.GRAY)
                root.alpha = 0.6f
            } else {
                tvTitle.paintFlags = tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                tvTitle.setTextColor(Color.parseColor("#212121"))
                root.alpha = 1.0f
            }

            cbCompleted.setOnCheckedChangeListener { _, isChecked ->
                task.isCompleted = isChecked
                onUpdate(task)
            }

            // Priority Indicator
            viewPriority.setBackgroundColor(when (task.priority) {
                1 -> Color.parseColor("#E57373") // High - Red
                2 -> Color.parseColor("#64B5F6") // Medium - Blue
                3 -> Color.parseColor("#81C784") // Low - Green
                else -> Color.GRAY
            })

            // Delete on long click
            root.setOnLongClickListener {
                showDeleteConfirmation(root.context, task)
                true
            }

            // Edit on click
            root.setOnClickListener {
                onClick(task)
            }
        }
    }

    private fun showDeleteConfirmation(context: Context, task: TaskEntity) {
        AlertDialog.Builder(context)
            .setTitle("Delete Task")
            .setMessage("Are you sure you want to delete this task?")
            .setPositiveButton("Delete") { _, _ ->
                onDelete(task)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun getItemCount() = tasks.size

    fun updateData(newTasks: List<TaskEntity>) {
        tasks = newTasks
        notifyDataSetChanged()
    }
}
