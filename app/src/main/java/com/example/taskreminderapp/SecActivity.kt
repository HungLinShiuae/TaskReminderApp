package com.example.taskreminderapp

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

class SecActivity : BaseActivity() {

    private var taskId: String? = null

    private lateinit var tvName: TextView
    private lateinit var tvContent: TextView
    private lateinit var tvTime: TextView

    // 原本的編輯結果接收器
    private val editTaskLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == Activity.RESULT_OK) {

                val data = result.data
                    ?: return@registerForActivityResult

                setResult(Activity.RESULT_OK, data)

                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_sec)

        tvName = findViewById(R.id.tv_secShowTaskName)

        tvContent = findViewById(R.id.tv_secShowTaskContent)

        tvTime = findViewById(R.id.tv_secShowTaskTime)

        val btRewriteTask =
            findViewById<Button>(R.id.bt_rewriteTask)

        taskId = intent.getStringExtra(TASK_ID)

        refreshTask()

        btRewriteTask.setOnClickListener {

            val task = ReminderState.tasks.find {
                it.task_id == taskId
            } ?: return@setOnClickListener

            val i = Intent(this, EditActivity::class.java)

            i.putExtra(TASK_EDIT, true)
            i.putExtra(TASK_ID, task.task_id)
            i.putExtra(TASK_NAME, task.task_name)
            i.putExtra(TASK_CONTENT, task.task_content)
            i.putExtra(TASK_TIME, task.task_time)

            editTaskLauncher.launch(i)
        }
    }

    override fun onResume() {

        super.onResume()

        refreshTask()
    }

    // 當 AlertDialog 修改任務時呼叫
    override fun onReminderChanged() {

        refreshTask()
    }

    // 從共用資料重新取得任務
    private fun refreshTask() {

        val task = ReminderState.tasks.find {
            it.task_id == taskId
        }

        // 如果目前顯示的任務已經被結束
        if (task == null) {

            finish()

            return
        }

        tvName.text = task.task_name

        tvContent.text = task.task_content

        tvTime.text = taskTime(task.task_time)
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

/* *原版程式*
package com.example.taskreminderapp

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class SecActivity : AppCompatActivity() {
    // 接收 EditActivity 修改完成後的結果
    private val editTaskLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == Activity.RESULT_OK) {

                val data = result.data
                    ?: return@registerForActivityResult

                // 將修改結果傳回 MainActivity
                setResult(Activity.RESULT_OK, data)

                // 關閉 SecActivity，直接返回主畫面
                finish()
            }
        }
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
        val task_id = intent.getStringExtra(TASK_ID)
        tv_secShowTaskName.text = task_name
        tv_secShowTaskContent.text = task_content
        tv_secShowTaskTime.text = taskTime(task_time)
        bt_rewriteTask.setOnClickListener {
            val i = Intent(this, EditActivity::class.java)
            i.putExtra(TASK_EDIT, true)
            i.putExtra(TASK_ID, task_id)
            i.putExtra(TASK_NAME, task_name)
            i.putExtra(TASK_CONTENT, task_content)
            i.putExtra(TASK_TIME, task_time)

            editTaskLauncher.launch(i)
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

 */
