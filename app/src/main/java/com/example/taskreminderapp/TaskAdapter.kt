package com.example.taskreminderapp

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class TaskAdapter(
    private val data: ArrayList<Task>,
    private val taskClickListener: (Task) -> Unit,       // 短按
    private val taskLongClickListener: (Task) -> Unit,   // 長按
    private val taskDeletedListener: (Task) -> Unit      // 刪除後通知主畫面
) : RecyclerView.Adapter<TaskAdapter.ViewHolder>() {

    // ★新增：儲存每個任務目前剩餘秒數
    private val remainingTimes = HashMap<String, Int>()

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
            remainingSeconds: Int,
            taskClickListener: (Task) -> Unit,
            deleteClickListener: (Task) -> Unit
        ) {

            // 原本顯示任務名稱與內容
            tv_adapterName.text = item.task_name
            tv_adapterContent.text = item.task_content

            // 時間改成固定值
            tv_adapterTime.text = formatCountdown(item.task_time)
            // 原本顯示完整資訊
            itemView.setOnClickListener {
                taskClickListener.invoke(item)
            }

            // 原本刪除任務
            iv_adapterDelete.setOnClickListener {
                deleteClickListener.invoke(item)
            }
        }

        // ★新增：將剩餘秒數轉換成 HH:mm:ss
        private fun formatCountdown(seconds: Int): String {

            val hour = seconds / 3600
            val minute = (seconds % 3600) / 60
            val second = seconds % 60

            return String.format(
                java.util.Locale.getDefault(),
                "%02d:%02d:%02d",
                hour,
                minute,
                second
            )
        }
    }

    // ★新增：更新指定任務的剩餘時間
    fun updateRemainingTime(taskId: String, seconds: Int) {

        remainingTimes[taskId] = seconds

        val position = data.indexOfFirst {
            it.task_id == taskId
        }

        if (position != -1) {
            notifyItemChanged(position)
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
        val remainingSeconds = remainingTimes.getOrPut(item.task_id) {
            item.task_time
        }

        holder.itemView.setOnLongClickListener {
            taskLongClickListener(item)
            true   // 長按已處理，不再觸發短按
        }

        holder.bind(
            item,
            remainingSeconds,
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

                // 刪除 Adapter 中的倒數資料
                remainingTimes.remove(deleteItem.task_id)

                // 更新 RecyclerView
                notifyItemRemoved(deletePosition)
            }
        }
    }
}




//package com.example.taskreminderapp
//
//import android.view.LayoutInflater
//import android.view.View
//import android.view.ViewGroup
//import android.widget.ImageView
//import android.widget.TextView
//import androidx.recyclerview.widget.RecyclerView
//import javax.xml.transform.ErrorListener
//
//class TaskAdapter (
//    private val data: ArrayList<Task>,
//    private val taskClickListener: (Task) -> Unit
//) : RecyclerView.Adapter<TaskAdapter.ViewHolder>() {
//    // 實作 RecyclerView.ViewHolder 來儲存View
//    class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
//        // 儲存 View 元件
//        private val tv_adapterName: TextView = v.findViewById(R.id.tv_adapterName)
//        private val tv_adapterContent: TextView = v.findViewById(R.id.tv_adapterContent)
//        private val tv_adapterTime: TextView=v.findViewById(R.id.tv_adapterTime)
//        private val iv_adapterDelete: ImageView = v.findViewById(R.id.iv_adapterDelete)
//
//        // 連結資料與 View
//        fun bind(item: Task
//                 ,taskClickListener:(Task)-> Unit
//                 ,deleteClickListener: (Task)->Unit) {
//            tv_adapterName.text=item.task_name
//            tv_adapterContent.text=item.task_content
//            tv_adapterTime.text=taskTime(item.task_time)
//            //顯示完整資訊
//            itemView.setOnClickListener {
//                taskClickListener.invoke(item)
//            }
//            //刪除任務
//            iv_adapterDelete.setOnClickListener {
//                deleteClickListener.invoke(item)
//            }
//        }
//    }
//    // 將總秒數轉換成「小時、分鐘、秒」
//    companion object {
//        private fun taskTime(task_time: Int): String {
//            val hour = task_time / 3600
//            val minute = (task_time % 3600) / 60
//            val second = task_time % 60
//            val result = StringBuilder("每")
//            // 小時不為 0 才顯示
//            if (hour != 0) {
//                result.append("${hour}時")
//            }
//            // 分鐘不為 0 才顯示
//            if (minute != 0) {
//                result.append("${minute}分")
//            }
//            // 秒數不為 0 才顯示
//            if (second != 0) {
//                result.append("${second}秒")
//            }
//            result.append("提醒")
//            return result.toString()
//        }
//    }
//
//    // 建立ViewHolder與Layout並連結彼此
//    override fun onCreateViewHolder(viewGroup: ViewGroup, position: Int): ViewHolder {
//        val v = LayoutInflater.from(viewGroup.context)
//            .inflate(R.layout.adapter_task, viewGroup, false)
//        return ViewHolder(v)
//    }
//
//    // 回傳資料數量
//    override fun getItemCount():Int{
//        return data.size
//    }
//    // 將資料指派給 ViewHolder 顯示
//    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
//        holder.bind(data[position],taskClickListener) { item ->
//            // 使用 remove() 刪除指定的資料
//            data.remove(item)
//            notifyDataSetChanged()
//        }
//    }
//}