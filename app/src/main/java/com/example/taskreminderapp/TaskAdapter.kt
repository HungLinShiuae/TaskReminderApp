package com.example.taskreminderapp

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

import android.widget.ProgressBar

class TaskAdapter(
    private val data: ArrayList<Task>,
    private val taskClickListener: (Task) -> Unit,       // 短按
    private val taskLongClickListener: (Task) -> Unit,   // 長按
    private val taskDeletedListener: (Task) -> Unit,      // 刪除後通知主畫面
    private val playClickListener: (Task) -> Unit        // 播放／暫停
) : RecyclerView.Adapter<TaskAdapter.ViewHolder>() {

    // ★新增：儲存每個任務目前剩餘秒數

    // 原本實作 RecyclerView.ViewHolder 來儲存 View
    class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {

        // 原本儲存 View 元件
        private val tv_adapterName: TextView =
            v.findViewById(R.id.tv_adapterName)

        private val tv_adapterContent: TextView =
            v.findViewById(R.id.tv_adapterContent)

        private val tv_adapterTime: TextView =
            v.findViewById(R.id.tv_adapterTime)

        private val iv_adapterDelete: ImageView =
            v.findViewById(R.id.iv_adapterDelete)

        // ★修改：連結資料與 View，加入剩餘秒數
        fun bind(
            item: Task,
            taskClickListener: (Task) -> Unit,
            deleteClickListener: (Task) -> Unit
        ) {

            // 原本顯示任務名稱與內容
            tv_adapterName.text = item.task_name
            tv_adapterContent.text = item.task_content

            // 時間改成固定值
            tv_adapterTime.text = formatTaskTime(item.task_time)
            // 原本顯示完整資訊
            itemView.setOnClickListener {
                taskClickListener.invoke(item)
            }

            // 原本刪除任務
            iv_adapterDelete.setOnClickListener {
                deleteClickListener.invoke(item)
            }
        }
        private fun formatTaskTime(seconds: Int): String {

            val hours = seconds / 3600
            val minutes = (seconds % 3600) / 60
            val remainingSeconds = seconds % 60

            val result = StringBuilder("每")

            if (hours > 0) {
                result.append("${hours}小時")
            }

            if (minutes > 0) {
                result.append("${minutes}分鐘")
            }

            if (remainingSeconds > 0) {
                result.append("${remainingSeconds}秒")
            }

            result.append("提醒")

            return result.toString()
        }
    }

    // 原本建立 ViewHolder 與 Layout 並連結彼此
    override fun onCreateViewHolder(
        viewGroup: ViewGroup,
        position: Int
    ): ViewHolder {

        val v = LayoutInflater.from(viewGroup.context)
            .inflate(R.layout.adapter_task, viewGroup, false)

        return ViewHolder(v)
    }

    // 原本回傳資料數量
    override fun getItemCount(): Int {
        return data.size
    }

    // ★修改：將資料指派給 ViewHolder，並顯示倒數時間
    override fun onBindViewHolder(
        holder: ViewHolder,
        position: Int
    ) {

        val item = data[position]
        // ★新增：第一次顯示時，使用任務原始設定時間

        val progressBar = holder.itemView.findViewById<ProgressBar>(R.id.pb_adapterProgress)
        val ivPlay = holder.itemView.findViewById<ImageView>(R.id.iv_adapterPlay)

        // 圓環 = 剩餘時間 / 原定時間
        val remaining = ReminderState.remainingTimes[item.task_id] ?: item.task_time
        progressBar.progress = remaining * 100 / item.task_time

        // 有倒數紀錄、沒暫停、沒到期 = 倒數中
        val running = item.task_id in ReminderState.remainingTimes &&
                item.task_id !in ReminderState.pausedTasks &&
                item.task_id !in ReminderState.expiredTasks

        ivPlay.setImageResource(
            if (running) android.R.drawable.ic_media_pause
            else android.R.drawable.ic_media_play
        )
        ivPlay.setOnClickListener { playClickListener(item) }


        holder.itemView.setOnLongClickListener {
            taskLongClickListener(item)
            true   // 長按已處理，不再觸發短按
        }

        holder.bind(
            item,
            taskClickListener
        ) { deleteItem ->

            val deletePosition = data.indexOf(deleteItem)

            if (deletePosition != -1) {

                // ★新增：通知 ReminderService 結束任務
                val intent = Intent(
                    holder.itemView.context,
                    ReminderService::class.java
                ).apply {
                    action = ReminderService.ACTION_FINISH

                    putExtra(
                        ReminderService.EXTRA_TASK_ID,
                        deleteItem.task_id
                    )
                }

                holder.itemView.context.startService(intent)

                // 原本刪除 RecyclerView 任務
                data.removeAt(deletePosition)
                taskDeletedListener(deleteItem)
                // 更新 RecyclerView
                notifyItemRemoved(deletePosition)
            }
        }
    }
}