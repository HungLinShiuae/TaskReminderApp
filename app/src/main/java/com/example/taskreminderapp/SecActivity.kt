package com.example.taskreminderapp

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class SecActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_sec)
        val tv_secShowTaskName =
            findViewById<TextView>(R.id.tv_secShowTaskName)
        val tv_secShowTaskContent =
            findViewById<TextView>(R.id.tv_secShowTaskContent)
        val tv_secShowTaskTime =
            findViewById<TextView>(R.id.tv_secShowTaskTime)
        val bt_rewriteTask =
            findViewById<Button>(R.id.bt_rewriteTask)
        val task_name =
            intent.getStringExtra(TASK_NAME) ?: ""
        val task_content =
            intent.getStringExtra(TASK_CONTENT) ?: ""
        val task_time =
            intent.getIntExtra(TASK_TIME, 0)
        tv_secShowTaskName.text = task_name
        tv_secShowTaskContent.text = task_content
        tv_secShowTaskTime.text = taskTime(task_time)
        bt_rewriteTask.setOnClickListener {
            // 修改任務功能之後再加入
        }
    }
    private fun taskTime(task_time: Int): String {
        val hour = task_time / 3600
        val minute = (task_time % 3600) / 60
        val second = task_time % 60
        val result = StringBuilder("每隔")
        if (hour != 0) {
            result.append("${hour}小時")
        }
        if (minute != 0) {
            result.append("${minute}分鐘")
        }
        if (second != 0) {
            result.append("${second}秒")
        }
        result.append("提醒")
        return result.toString()
    }
}
