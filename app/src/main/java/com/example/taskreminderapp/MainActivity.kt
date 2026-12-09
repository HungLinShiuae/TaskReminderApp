package com.example.taskreminderapp

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    //容器控制
    private lateinit var adapter: TaskAdapter
    //任務陣列
    private val tasks= ArrayList<Task>()
    private val clockHandler= Handler(Looper.getMainLooper())
    //接收資料並塞入任務陣列
    private val startForResult=registerForActivityResult(
    ActivityResultContracts.StartActivityForResult()
    ) { result: ActivityResult ->
        if (result.resultCode == Activity.RESULT_OK) {
            // 取得回傳的 Intent，並從 Intent 中取得聯絡人資訊
            val intent = result.data
            //有東西就塞，沒東西就塞空值或0
            val task_name = intent?.getStringExtra(TASK_NAME) ?: ""
            val task_content = intent?.getStringExtra(TASK_CONTENT) ?: ""
            val task_time = intent?.getIntExtra(TASK_TIME, 0) ?: 0
            //確定你真的有塞東西要新增
            if (task_name.isNotBlank() && task_time > 0) {
                tasks.add(Task(task_name, task_content,task_time))
                adapter.notifyDataSetChanged()
            }
        }
    }

    //主畫面實作
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        val rv_showTask = findViewById<RecyclerView>(R.id.rv_showTask)//清單
        val bt_newTask = findViewById<Button>(R.id.bt_newTask)//按鈕
        val linearLayoutManager = LinearLayoutManager(this)//垂直排列設定管理
        linearLayoutManager.orientation = LinearLayoutManager.VERTICAL//排列為垂直
        rv_showTask.layoutManager = linearLayoutManager//整套丟給清單去設定
        //測試用丟入
        tasks.add(
            Task(
                task_name = "Android 作業",
                task_content = "完成 RecyclerView",
                task_time = 635
            )
        )
        tasks.add(
            Task(
                task_name = "計算機結構",
                task_content = "複習 Pipeline",
                task_time = 30
            )
        )
        adapter = TaskAdapter(tasks) { item ->//容器變數
            val i = Intent(
                this,
                SecActivity::class.java
            )
            i.putExtra(TASK_NAME, item.task_name)
            i.putExtra(TASK_CONTENT, item.task_content)
            i.putExtra(TASK_TIME, item.task_time)
            startActivity(i)
        }
        rv_showTask.adapter = adapter//丟給清單去設定
        // 設定按鈕監聽器，使用 startForResult 前往 SecActivity
        bt_newTask.setOnClickListener {//按按鈕，跳去設定新的聯絡人
            //請實作EditActivity.kt
            //val intent = Intent(this, EditActivity::class.java)
            //啟動
            //startForResult.launch(intent)
        }
    }

    //下面這三個跟時鐘有關，其他人不用看
    private val clockRunnable = object : Runnable {
        override fun run() {
            val tvShowClock =
                findViewById<TextView>(R.id.tv_showClock)

            val formatter =
                SimpleDateFormat("HH:mm:ss", Locale.getDefault())

            tvShowClock.text = formatter.format(Date())

            clockHandler.postDelayed(this, 1000)
        }
    }
    override fun onStart() {
        super.onStart()
        // 開始更新時間
        clockHandler.post(clockRunnable)
    }
    override fun onStop() {
        super.onStop()
        // 離開畫面時停止更新，避免重複執行與資源浪費
        clockHandler.removeCallbacks(clockRunnable)
    }
}