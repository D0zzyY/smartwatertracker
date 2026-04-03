package com.smartwater.tracker.ui.history

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.smartwater.tracker.data.model.MeterReading
import com.smartwater.tracker.databinding.ItemReadingBinding
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Locale

class ReadingHistoryAdapter :
    ListAdapter<MeterReading, ReadingHistoryAdapter.ViewHolder>(DiffCallback()) {

    private val fmt = DecimalFormat("#,##0.0")

    inner class ViewHolder(private val binding: ItemReadingBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: MeterReading) {
            binding.apply {
                try {
                    val inputFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val outputFmt = SimpleDateFormat("dd\nMMM", Locale.getDefault())
                    val dateObj = inputFmt.parse(item.date)
                    tvDate.text = if (dateObj != null) outputFmt.format(dateObj) else item.date
                } catch (_: Exception) {
                    tvDate.text = item.date
                }

                tvReading.text = "${fmt.format(item.reading)} L"
                tvConsumption.text = "+ ${fmt.format(item.consumption)} L used"
                tvSource.text = if (item.source == "iot") "IoT" else "Manual"
                tvNotes.text = item.notes.ifEmpty { "No notes" }

                val color = when {
                    item.consumption > 3000 -> Color.parseColor("#FEE2E2")
                    item.consumption > 1500 -> Color.parseColor("#FEF3C7")
                    else -> Color.parseColor("#ECFDF5")
                }
                cardRoot.setCardBackgroundColor(color)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemReadingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class DiffCallback : DiffUtil.ItemCallback<MeterReading>() {
        override fun areItemsTheSame(a: MeterReading, b: MeterReading) = a.id == b.id
        override fun areContentsTheSame(a: MeterReading, b: MeterReading) = a == b
    }
}
