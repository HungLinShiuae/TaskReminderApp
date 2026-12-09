package com.example.taskreminderapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import javax.xml.transform.ErrorListener

class TaskAdapter (
    private val data: ArrayList<Task>,
    private val taskClickListener: (Task) -> Unit
) : RecyclerView.Adapter<TaskAdapter.ViewHolder>() {
    // 實作 RecyclerView.ViewHolder 來儲存View
    class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
        // 儲存 View 元件
        private val tv_adapterName: TextView = v.findViewById(R.id.tv_adapterName)
        private val tv_adapterContent: TextView = v.findViewById(R.id.tv_adapterContent)
        private val tv_adapterTime: TextView=v.findViewById(R.id.tv_adapterTime)
        private val iv_adapterDelete: ImageView = v.findViewById(R.id.iv_adapterDelete)

        // 連結資料與 View
        fun bind(item: Task
                 ,taskClickListener:(Task)-> Unit
                 ,deleteClickListener: (Task)->Unit) {
            tv_adapterName.text=item.task_name
            tv_adapterContent.text=item.task_content
            tv_adapterTime.text=taskTime(item.task_time)
            //顯示完整資訊
            itemView.setOnClickListener {
                taskClickListener.invoke(item)
            }
            //刪除任務
            iv_adapterDelete.setOnClickListener {
                deleteClickListener.invoke(item)
            }
        }
    }
    // 將總秒數轉換成「小時、分鐘、秒」
    companion object {
        private fun taskTime(task_time: Int): String {
            val hour = task_time / 3600
            val minute = (task_time % 3600) / 60
            val second = task_time % 60
            val result = StringBuilder("每")
            // 小時不為 0 才顯示
            if (hour != 0) {
                result.append("${hour}時")
            }
            // 分鐘不為 0 才顯示
            if (minute != 0) {
                result.append("${minute}分")
            }
            // 秒數不為 0 才顯示
            if (second != 0) {
                result.append("${second}秒")
            }
            result.append("提醒")
            return result.toString()
        }
    }

    // 建立ViewHolder與Layout並連結彼此
    override fun onCreateViewHolder(viewGroup: ViewGroup, position: Int): ViewHolder {
        val v = LayoutInflater.from(viewGroup.context)
            .inflate(R.layout.adapter_task, viewGroup, false)
        return ViewHolder(v)
    }

    // 回傳資料數量
    override fun getItemCount():Int{
        return data.size
    }
    // 將資料指派給 ViewHolder 顯示
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(data[position],taskClickListener) { item ->
            // 使用 remove() 刪除指定的資料
            data.remove(item)
            notifyDataSetChanged()
        }
    }
}