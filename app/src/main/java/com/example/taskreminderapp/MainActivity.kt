package com.example.taskreminderapp

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    // 原本容器控制
    private lateinit var adapter: TaskAdapter

    // 原本任務陣列
    private val tasks = ArrayList<Task>()

    private val clockHandler = Handler(Looper.getMainLooper())

    // ★新增：避免同一個任務重複跳出對話方塊
    private val showingDialogs = HashSet<String>()

    // ★新增：Receiver 註冊狀態
    private var receiverRegistered = false

    // 接收從 SecActivity 修改後回傳的任務資料
    private val secTaskLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == Activity.RESULT_OK) {

                val data = result.data
                    ?: return@registerForActivityResult

                val taskId = data.getStringExtra(TASK_ID)
                    ?: return@registerForActivityResult

                val taskName = data.getStringExtra(TASK_NAME)
                    ?: return@registerForActivityResult

                val taskContent = data.getStringExtra(TASK_CONTENT)
                    ?: return@registerForActivityResult

                val taskTime = data.getIntExtra(TASK_TIME, 30)

                val index = tasks.indexOfFirst {
                    it.task_id == taskId
                }

                if (index != -1) {

                    val updatedTask = Task(
                        task_name = taskName,
                        task_content = taskContent,
                        task_time = taskTime,
                        task_id = taskId
                    )

                    // 更新原本任務
                    tasks[index] = updatedTask

                    // 更新 RecyclerView
                    adapter.notifyItemChanged(index)

                    // 重新開始倒數
                    sendTaskToService(updatedTask)

                    showingDialogs.remove(taskId)
                }
            }
        }

    // ★新增：接收 EditActivity 回傳資料
    private val editTaskLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == Activity.RESULT_OK) {

                val data = result.data ?: return@registerForActivityResult

                val taskName =
                    data.getStringExtra(TASK_NAME)
                        ?: return@registerForActivityResult

                val taskContent =
                    data.getStringExtra(TASK_CONTENT)
                        ?: return@registerForActivityResult

                val taskTime =
                    data.getIntExtra(TASK_TIME, 30)

                val taskId = data.getStringExtra(TASK_ID)

                if (taskId != null) {

                    // ★修改：修改原本任務，保留 task_id
                    val index = tasks.indexOfFirst {
                        it.task_id == taskId
                    }

                    if (index != -1) {

                        val updatedTask = Task(
                            task_name = taskName,
                            task_content = taskContent,
                            task_time = taskTime,
                            task_id = taskId
                        )

                        tasks[index] = updatedTask

                        adapter.notifyItemChanged(index)

                        // ★新增：重新啟動原任務倒數
                        sendTaskToService(updatedTask)

                        showingDialogs.remove(taskId)
                    }

                } else {

                    // 原本新增任務的流程
                    val newTask = Task(
                        task_name = taskName,
                        task_content = taskContent,
                        task_time = taskTime
                    )

                    tasks.add(newTask)

                    adapter.notifyItemInserted(tasks.size - 1)

                    // ★新增：將新任務交給 Service
                    sendTaskToService(newTask)
                }
            }
        }

    // ★新增：接收 ReminderService 廣播
    private val taskUpdateReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context?, intent: Intent?) {

            if (intent == null) return

            when (intent.action) {

                // ★新增：更新 RecyclerView 倒數時間
                ReminderService.ACTION_TICK -> {

                    val taskId =
                        intent.getStringExtra(ReminderService.EXTRA_TASK_ID) ?: return

                    val seconds =
                        intent.getIntExtra(
                            ReminderService.EXTRA_REMAINING_SECONDS,
                            0
                        )

                    adapter.updateRemainingTime(taskId, seconds)
                }

                // ★新增：顯示 Toast
                ReminderService.ACTION_TOAST -> {

                    val message =
                        intent.getStringExtra(ReminderService.EXTRA_MESSAGE) ?: return

                    Toast.makeText(
                        this@MainActivity,
                        message,
                        Toast.LENGTH_SHORT
                    ).show()
                }

                // ★新增：任務到期，顯示 AlertDialog
                ReminderService.ACTION_EXPIRED -> {

                    val taskId =
                        intent.getStringExtra(ReminderService.EXTRA_TASK_ID) ?: return

                    showTaskDialog(taskId)
                }
            }
        }
    }

    // 主畫面實作
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val rv_showTask = findViewById<RecyclerView>(R.id.rv_showTask)
        val bt_newTask = findViewById<Button>(R.id.bt_newTask)

        // 原本垂直排列設定
        val linearLayoutManager = LinearLayoutManager(this)
        linearLayoutManager.orientation = LinearLayoutManager.VERTICAL
        rv_showTask.layoutManager = linearLayoutManager

        /*原本測試用任務*/
        val task2 = Task(
            task_name = "計算機結構",
            task_content = "複習 Pipeline",
            task_time = 30
        )
        tasks.add(task2)


        // 原本容器變數
        adapter = TaskAdapter(tasks) { item ->

            // 原本點擊任務，進入詳細資料頁面
            val i = Intent(
                this,
                SecActivity::class.java
            )

            i.putExtra(TASK_NAME, item.task_name)
            i.putExtra(TASK_CONTENT, item.task_content)
            i.putExtra(TASK_TIME, item.task_time)
            i.putExtra(TASK_ID, item.task_id)

            secTaskLauncher.launch(i)
        }

        rv_showTask.adapter = adapter

        // 原本新增任務按鈕
        bt_newTask.setOnClickListener {

            val intent = Intent(this, EditActivity::class.java)

            editTaskLauncher.launch(intent)
        }

        // ★新增：將原本測試任務傳給 ReminderService
        for (task in tasks) {
            sendTaskToService(task)
        }

        Toast.makeText(
            this,
            "目前有 ${tasks.size} 個任務",
            Toast.LENGTH_SHORT
        ).show()
    }

    // ★新增：顯示任務到期對話方塊
    private fun showTaskDialog(taskId: String) {

        val task = tasks.find {
            it.task_id == taskId
        } ?: return

        // 防止重複顯示
        if (!showingDialogs.add(taskId)) return

        AlertDialog.Builder(this)
            .setTitle(task.task_name)
            .setMessage(task.task_content)

            // 中立按鈕：修改任務時間
            .setNeutralButton("修改任務時間") { _, _ ->

                val intent = Intent(this, EditActivity::class.java)

                intent.putExtra(IS_EDIT, true)
                intent.putExtra(TASK_ID, task.task_id)
                intent.putExtra(TASK_NAME, task.task_name)
                intent.putExtra(TASK_CONTENT, task.task_content)
                intent.putExtra(TASK_TIME, task.task_time)

                editTaskLauncher.launch(intent)
            }

            // 負面按鈕：延後五分鐘
            .setNegativeButton("延後5分鐘") { _, _ ->

                val intent = Intent(this, ReminderService::class.java).apply {
                    action = ReminderService.ACTION_DELAY
                    putExtra(ReminderService.EXTRA_TASK_ID, task.task_id)
                }

                startService(intent)

                showingDialogs.remove(taskId)

                Toast.makeText(
                    this,
                    "已幫你延後5分鐘",
                    Toast.LENGTH_SHORT
                ).show()
            }

            // 正面按鈕：結束任務
            .setPositiveButton("結束任務") { _, _ ->

                val intent = Intent(this, ReminderService::class.java).apply {
                    action = ReminderService.ACTION_FINISH
                    putExtra(ReminderService.EXTRA_TASK_ID, task.task_id)
                }

                startService(intent)

                val index = tasks.indexOfFirst {
                    it.task_id == taskId
                }

                if (index != -1) {
                    tasks.removeAt(index)
                    adapter.notifyItemRemoved(index)
                }

                showingDialogs.remove(taskId)

                Toast.makeText(
                    this,
                    "剩餘 ${tasks.size} 個任務",
                    Toast.LENGTH_SHORT
                ).show()
            }

            .setOnCancelListener {
                showingDialogs.remove(taskId)
            }

            .show()
    }

    // ★新增：將單筆任務傳送至 ReminderService
    private fun sendTaskToService(task: Task) {

        val serviceIntent = Intent(
            this,
            ReminderService::class.java
        )

        serviceIntent.putExtra(ReminderService.EXTRA_TASK_ID, task.task_id)
        serviceIntent.putExtra(ReminderService.TASK_NAME, task.task_name)
        serviceIntent.putExtra(ReminderService.TASK_CONTENT, task.task_content)
        serviceIntent.putExtra(ReminderService.TASK_TIME, task.task_time)

        startService(serviceIntent)
    }

    // 原本時鐘更新功能
    private val clockRunnable = object : Runnable {

        override fun run() {

            val tvShowClock =
                findViewById<TextView>(R.id.tv_showClock)

            val formatter =
                java.text.SimpleDateFormat(
                    "HH:mm:ss",
                    java.util.Locale.getDefault()
                )

            tvShowClock.text = formatter.format(java.util.Date())

            clockHandler.postDelayed(this, 1000)
        }
    }

    override fun onStart() {
        super.onStart()

        // ★新增：註冊 Service 廣播接收器
        if (!receiverRegistered) {

            val filter = IntentFilter().apply {
                addAction(ReminderService.ACTION_TICK)
                addAction(ReminderService.ACTION_TOAST)
                addAction(ReminderService.ACTION_EXPIRED)
            }

            ContextCompat.registerReceiver(
                this,
                taskUpdateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            receiverRegistered = true
        }

        // 原本開始更新時間
        clockHandler.post(clockRunnable)
    }

    override fun onStop() {
        super.onStop()

        // 原本停止時鐘
        clockHandler.removeCallbacks(clockRunnable)

        // ★新增：解除廣播接收器
        if (receiverRegistered) {
            unregisterReceiver(taskUpdateReceiver)
            receiverRegistered = false
        }
    }
}




//package com.example.taskreminderapp
//
//import android.app.Activity
//import android.content.Intent
//import android.os.Bundle
//import android.os.Handler
//import android.os.Looper
//import android.widget.Button
//import android.widget.TextView
//import android.widget.Toast
//import androidx.activity.enableEdgeToEdge
//import androidx.appcompat.app.AppCompatActivity
//import androidx.activity.result.*
//import androidx.activity.result.contract.ActivityResultContracts
//import androidx.core.view.ViewCompat
//import androidx.core.view.WindowInsetsCompat
//import androidx.recyclerview.widget.LinearLayoutManager
//import androidx.recyclerview.widget.RecyclerView
//import java.text.SimpleDateFormat
//import java.util.Date
//import java.util.Locale
//
//class MainActivity : AppCompatActivity() {
//
//    //容器控制
//    private lateinit var adapter: TaskAdapter
//    //任務陣列
//    private val tasks= ArrayList<Task>()
//    private val clockHandler= Handler(Looper.getMainLooper())
//    //接收資料並塞入任務陣列
//    private val startForResult=registerForActivityResult(
//    ActivityResultContracts.StartActivityForResult()
//    ) { result: ActivityResult ->
//        if (result.resultCode == Activity.RESULT_OK) {
//            // 取得回傳的 Intent，並從 Intent 中取得聯絡人資訊
//            val intent = result.data
//            //有東西就塞，沒東西就塞空值或0
//            val task_name = intent?.getStringExtra(TASK_NAME) ?: ""
//            val task_content = intent?.getStringExtra(TASK_CONTENT) ?: ""
//            val task_time = intent?.getIntExtra(TASK_TIME, 0) ?: 0
//            //確定你真的有塞東西要新增
//            if (task_name.isNotBlank() && task_time > 0) {
//                tasks.add(Task(task_name, task_content,task_time))
//                adapter.notifyDataSetChanged()
//
//                // 將新任務傳給 ReminderService
//                val newTask = Task(task_name, task_content, task_time)
//                sendTaskToService(newTask)
//            }
//        }
//    }
//
//    //主畫面實作
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        enableEdgeToEdge()
//        setContentView(R.layout.activity_main)
//        val rv_showTask = findViewById<RecyclerView>(R.id.rv_showTask)//清單
//        val bt_newTask = findViewById<Button>(R.id.bt_newTask)//按鈕
//        val linearLayoutManager = LinearLayoutManager(this)//垂直排列設定管理
//        linearLayoutManager.orientation = LinearLayoutManager.VERTICAL//排列為垂直
//        rv_showTask.layoutManager = linearLayoutManager//整套丟給清單去設定
//        //測試用丟入
//        tasks.add(
//            Task(
//                task_name = "Android 作業",
//                task_content = "完成 RecyclerView",
//                task_time = 635
//            )
//        )
//        tasks.add(
//            Task(
//                task_name = "計算機結構",
//                task_content = "複習 Pipeline",
//                task_time = 30
//            )
//        )
//        adapter = TaskAdapter(tasks) { item ->//容器變數
//            val i = Intent(
//                this,
//                SecActivity::class.java
//            )
//            i.putExtra(TASK_NAME, item.task_name)
//            i.putExtra(TASK_CONTENT, item.task_content)
//            i.putExtra(TASK_TIME, item.task_time)
//            startActivity(i)
//        }
//        rv_showTask.adapter = adapter//丟給清單去設定
//        // 設定按鈕監聽器，使用 startForResult 前往 SecActivity
//        bt_newTask.setOnClickListener {//按按鈕，跳去設定新的聯絡人
//
//            //請實作EditActivity.kt
//            val intent = Intent(this, EditActivity::class.java)
//            //啟動
//            startForResult.launch(intent)
//        }
//
//        for (task in tasks) {
//            sendTaskToService(task)
//        }
//
//        Toast.makeText(
//            this,
//            "目前有 ${tasks.size} 個任務",
//            Toast.LENGTH_SHORT
//        ).show()
//
//
//    }
//
//    // 將單筆任務傳送給 ReminderService
//    private fun sendTaskToService(task: Task) {
//
//        // 建立要傳送給 ReminderService 的 Intent
//        val serviceIntent = Intent(
//            this,
//            ReminderService::class.java
//        )
//
//        // 傳送任務唯一識別碼
//        serviceIntent.putExtra(ReminderService.EXTRA_TASK_ID,task.task_id)
//
//        // 傳送任務名稱
//        serviceIntent.putExtra(TASK_NAME, task.task_name)
//
//        // 傳送任務內容
//        serviceIntent.putExtra(TASK_CONTENT, task.task_content)
//
//        // 傳送倒數時間（秒）
//        serviceIntent.putExtra(TASK_TIME, task.task_time)
//
//        // 啟動 Service，並將 Intent 傳給它
//        startService(serviceIntent)
//    }
//
//
//    //下面這三個跟時鐘有關，其他人不用看
//    private val clockRunnable = object : Runnable {
//        override fun run() {
//            val tvShowClock =
//                findViewById<TextView>(R.id.tv_showClock)
//
//            val formatter =
//                SimpleDateFormat("HH:mm:ss", Locale.getDefault())
//
//            tvShowClock.text = formatter.format(Date())
//
//            clockHandler.postDelayed(this, 1000)
//        }
//    }
//    override fun onStart() {
//        super.onStart()
//        // 開始更新時間
//        clockHandler.post(clockRunnable)
//    }
//    override fun onStop() {
//        super.onStop()
//        // 離開畫面時停止更新，避免重複執行與資源浪費
//        clockHandler.removeCallbacks(clockRunnable)
//    }
//}