package com.example.taskreminderapp

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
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
import android.Manifest
import android.os.Build

class MainActivity : /* *替換* AppCompatActivity() */ BaseActivity() {
    //容器控制
    private lateinit var adapter: TaskAdapter
    //任務陣列
    private lateinit var tv_showWeather: TextView
    private lateinit var rv_showTask: RecyclerView
    private lateinit var bt_newTask: Button

    private lateinit var timerBox: android.view.View
    private var selectedTaskId: String? = null   // 倒數框目前顯示哪個任務
    private val tasks = /* *替換* ArrayList<Task>()*/ ReminderState.tasks
    //時鐘顯示
    private val clockHandler = Handler(Looper.getMainLooper())
    //天氣顯示
    private val weatherHandler = Handler(Looper.getMainLooper())
    //避免同一個任務重複跳出對話方塊
    /* *移除*private val showingDialogs = HashSet<String>()*/
    //Receiver註冊
    //地點管理
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    //天氣服務程式
    private val weatherHelper = WeatherHelper()
    // 接收從SecActivity修改後回傳的任務資料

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
                    stopTimer(taskId)
                    /* *移除* showingDialogs.remove(taskId)*/
                }
            }
        }
    //接收EditActivity回傳資料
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
                        stopTimer(taskId)
                        /* *移除* showingDialogs.remove(taskId)*/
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
//                    將新任務交給Service
//                    sendTaskToService(newTask)
                }
            }
        }

    private var hasAskedNotificationPermission = false

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->

            if (!isGranted) {
                Toast.makeText(
                    this,
                    "未開啟通知權限，App外將無法收到任務通知",
                    Toast.LENGTH_SHORT
                ).show()
            }

            // 通知權限處理完畢後，再確認定位權限
            checkLocationPermission()
        }

    //接收ReminderService廣播
    // 主畫面實作
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        //設定主畫面動作元件
        tv_showWeather = findViewById(R.id.tv_showWeather)
        tv_showWeather.setOnClickListener {
            checkLocationPermission()
        }
        rv_showTask = findViewById(R.id.rv_showTask)
        bt_newTask = findViewById(R.id.bt_newTask)
        timerBox = findViewById(R.id.timerBox)
        //建立定位管理器
        fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(this)
        // *移除1227_1*，將確認通知權限放在位置權限之前 checkLocationPermission()
        //垂直排列設定
        val linearLayoutManager = LinearLayoutManager(this)
        linearLayoutManager.orientation = LinearLayoutManager.VERTICAL
        rv_showTask.layoutManager = linearLayoutManager

        /*測試用任務*/
        val task1 = Task(
            task_name = "煮雞蛋",
            task_content = "我看看內容會顯示多長才會被主畫面裁掉",
            task_time = 25
        )
        val task2 = Task(
            task_name = "收衣服",
            task_content = "我看看內容會顯示多長才會被主畫面裁掉",
            task_time = 15
        )
        tasks.add(task1)
        tasks.add(task2)

        //容器變數
        adapter = TaskAdapter(

            tasks,

            // ① 短按：在倒數框顯示
            { item ->
                selectedTaskId = item.task_id
                updateTimerBox()
            },
            // ② 長按：進入任務詳細頁
            { item ->

                val intent = Intent(
                    this,
                    SecActivity::class.java
                )

                intent.putExtra(TASK_ID, item.task_id)
                intent.putExtra(TASK_NAME, item.task_name)
                intent.putExtra(TASK_CONTENT, item.task_content)
                intent.putExtra(TASK_TIME, item.task_time)

                secTaskLauncher.launch(intent)
            },

//            // ② 長按：暫停／繼續倒數
//            { item ->
//
//                val isPaused =
//                    item.task_id in ReminderState.pausedTasks
//
//                val action = if (isPaused) {
//                    ReminderService.ACTION_RESUME
//                } else {
//                    ReminderService.ACTION_PAUSE
//                }
//
//                val intent = Intent(
//                    this,
//                    ReminderService::class.java
//                ).apply {
//
//                    this.action = action
//
//                    putExtra(
//                        ReminderService.EXTRA_TASK_ID,
//                        item.task_id
//                    )
//                }
//
//                startService(intent)
//
//                if (isPaused) {
//
//                    ReminderState.pausedTasks.remove(item.task_id)
//
//                    Toast.makeText(
//                        this,
//                        "任務已繼續",
//                        Toast.LENGTH_SHORT
//                    ).show()
//
//                } else {
//
//                    ReminderState.pausedTasks.add(item.task_id)
//
//                    Toast.makeText(
//                        this,
//                        "任務已暫停",
//                        Toast.LENGTH_SHORT
//                    ).show()
//                }
//            },

            // ③ 刪除任務後：清除狀態
            { item ->

                ReminderState.expiredTasks.remove(item.task_id)

                ReminderState.remainingTimes.remove(item.task_id)

                ReminderState.editingTasks.remove(item.task_id)

                ReminderState.pausedTasks.remove(item.task_id)

                ReminderNotification.cancel(this, item.task_id)

                updateTimerBox()//清除倒數框
            },

            // ④ 按下播放鍵
            { item ->
                togglePlay(item)
            }
        )
        rv_showTask.adapter = adapter
        //新增任務按鈕
        bt_newTask.setOnClickListener {
            val intent = Intent(this, EditActivity::class.java)
            editTaskLauncher.launch(intent)

        }
        ReminderNotification.createChannel(this)

        updateTimerBox()

        handleNotificationIntent(intent)

        // *新增1227_1* App啟動時開始確認權限
        checkNotificationPermission()
    }
    //將單筆任務傳送至TimerBox
    private fun updateTimerBox() {
        // 倒數框和列表的元件 ID 相同，所以要指定從 timerBox 裡面找
        val tvName = timerBox.findViewById<TextView>(R.id.tv_adapterName)
        val tvContent = timerBox.findViewById<TextView>(R.id.tv_adapterContent)
        val tvTime = timerBox.findViewById<TextView>(R.id.tv_adapterTime)

        val task = tasks.find { it.task_id == selectedTaskId }

        if (task == null) {          // 還沒選，或任務已被刪除
            tvName.text = "請選擇任務"
            tvContent.text = "短按:查看倒數/長按修改"
            tvTime.text = "00:00:00"
            return
        }

        // 沒有倒數紀錄，就顯示原本設定的時間
        val seconds = ReminderState.remainingTimes[task.task_id] ?: task.task_time

        tvName.text = task.task_name
        tvContent.text = task.task_content
        tvTime.text = String.format(
            "%02d:%02d:%02d",
            seconds / 3600, (seconds % 3600) / 60, seconds % 60
        )
    }

    private fun togglePlay(task: Task) {
        val id = task.task_id
        if (id in ReminderState.expiredTasks) return   // 到期的交給對話框處理

        if (id !in ReminderState.remainingTimes) {
            sendTaskToService(task)                    // 還沒開始 → 開始
        } else {
            val paused = id in ReminderState.pausedTasks
            val intent = Intent(this, ReminderService::class.java).apply {
                action = if (paused) ReminderService.ACTION_RESUME
                else ReminderService.ACTION_PAUSE
                putExtra(ReminderService.EXTRA_TASK_ID, id)
            }
            startService(intent)

            if (paused) ReminderState.pausedTasks.remove(id)
            else ReminderState.pausedTasks.add(id)
        }
        onReminderChanged()   // 更新列表和倒數框
    }

    //將單筆任務傳送至ReminderService
    private fun sendTaskToService(task: Task) {

        // *新增*
        // 清除原本的到期提醒
        ReminderState.expiredTasks.remove(task.task_id)
        ReminderState.pausedTasks.remove(task.task_id)
        // 更新目前倒數時間
        ReminderState.remainingTimes[task.task_id] =
            task.task_time

        val serviceIntent = Intent(
            this,
            ReminderService::class.java
        )
        serviceIntent.putExtra(ReminderService.EXTRA_TASK_ID, task.task_id)
        serviceIntent.putExtra(ReminderService.TASK_NAME, task.task_name)
        serviceIntent.putExtra(ReminderService.TASK_CONTENT, task.task_content)
        serviceIntent.putExtra(ReminderService.TASK_TIME, task.task_time)
        // *替換1227* startService(serviceIntent)
        ContextCompat.startForegroundService(
            this,
            serviceIntent
        )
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
    private val weatherRunnable = object : Runnable {
        override fun run() {

            /* *修改1227_1*，由於Runnable在onStart()就會開始執行，有可能在通知權限尚未確認時，又提出定位權限申請，因此改成下方寫法較妥當
            // 重新取得位置並查詢天氣
            checkLocationPermission()
            */
            // *新增1227_1* 重新取得位置並查詢天氣，組長的寫法
            getCurrentLocation()
            // 10分鐘後再次執行
            weatherHandler.postDelayed(
                this,
                10 * 60 * 1000L
            )
        }
    }

    // Service 每秒送出 TICK，收到就更新倒數框
    private val tickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val id = intent?.getStringExtra(ReminderService.EXTRA_TASK_ID)
            val index = tasks.indexOfFirst { it.task_id == id }
            if (index != -1) adapter.notifyItemChanged(index, "tick")  // 只更新那一列
            updateTimerBox()
        }
    }

    override fun onStart() {
        super.onStart()
        // 每秒更新時鐘
        clockHandler.removeCallbacks(clockRunnable)
        clockHandler.post(clockRunnable)

        // 每10分鐘更新天氣
        weatherHandler.removeCallbacks(weatherRunnable)
        weatherHandler.post(weatherRunnable)
        // 註冊接收器：開始收聽 Service 的倒數廣播
        ContextCompat.registerReceiver(
            this,
            tickReceiver,
            IntentFilter(ReminderService.ACTION_TICK),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }
    override fun onStop() {
        // 停止時鐘
        clockHandler.removeCallbacks(clockRunnable)
        // 停止天氣更新
        weatherHandler.removeCallbacks(weatherRunnable)
        // 取消註冊：畫面看不到時，停止收聽倒數廣播
        unregisterReceiver(tickReceiver)
        super.onStop()

    }
    // *新增*
    override fun onResume() {

        super.onResume()

        onReminderChanged()
    }
    // *新增*
    override fun onReminderChanged() {

        if (!::adapter.isInitialized) return

        adapter.notifyDataSetChanged()
        updateTimerBox()//更新倒數框
    }

    // *新增1227*
    override fun onNewIntent(intent: Intent) {

        super.onNewIntent(intent)

        setIntent(intent)

        handleNotificationIntent(intent)
    }

    // *新增1227_1*
    private fun checkNotificationPermission() {

        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            // 尚未取得通知權限
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )

        } else {

            // 不需要申請通知權限，直接確認定位權限
            checkLocationPermission()
        }
    }

    private fun checkLocationPermission() {

        val finePermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        )

        val coarsePermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (
            finePermission == PackageManager.PERMISSION_GRANTED ||
            coarsePermission == PackageManager.PERMISSION_GRANTED
        ) {

            getCurrentLocation()

        } else {

            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }
    private fun getCurrentLocation() {

        val finePermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        )

        val coarsePermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (
            finePermission != PackageManager.PERMISSION_GRANTED &&
            coarsePermission != PackageManager.PERMISSION_GRANTED
        ) {
            tv_showWeather.text = "未獲權限"
            return
        }
        tv_showWeather.text = "讀取中..."
        // 建立定位取消控制器
        val cancellationTokenSource = CancellationTokenSource()
        // 最多等待15秒
        val handler = Handler(Looper.getMainLooper())
        var completed = false
        val timeoutRunnable = Runnable {
            if (!completed) {

                completed = true

                cancellationTokenSource.cancel()

                tv_showWeather.text = "定位逾時"
            }
        }
        handler.postDelayed(timeoutRunnable, 15000L)
        // 使用 Google Fused Location Provider
        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            cancellationTokenSource.token
        )
            .addOnSuccessListener { location ->
                if (!completed) {

                    completed = true

                    handler.removeCallbacks(timeoutRunnable)

                    if (location != null) {

                        // 定位成功，開始查詢天氣
                        loadWeather(
                            location.latitude,
                            location.longitude
                        )

                    } else {

                        tv_showWeather.text = "無法取得位置"
                    }
                }
            }
            .addOnFailureListener {

                if (!completed) {

                    completed = true

                    handler.removeCallbacks(timeoutRunnable)

                    tv_showWeather.text = "定位失敗"
                }
            }
    }
    private val locationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val granted = permissions.values.any { it }

            if (granted) {
                getCurrentLocation()
            } else {
                tv_showWeather.text="未獲權限"
            }
        }
    private fun loadWeather(
        latitude: Double,
        longitude: Double
    ) {
        // 第一次查詢才顯示讀取中
        if (tv_showWeather.text.toString() == "天空/氣溫") {
            tv_showWeather.text = "讀取中..."
        }
        weatherHelper.getWeather(
            latitude,
            longitude
        ) { weatherData, error ->
            if (weatherData != null) {
                tv_showWeather.text =
                    "${weatherData.weather}/${weatherData.temperature}°"
            } else {
                // 如果已經有舊資料，就保留舊資料
                if (
                    tv_showWeather.text.toString() == "讀取中..." ||
                    tv_showWeather.text.toString() == "天空/氣溫"
                ) {
                    tv_showWeather.text = "存取失敗"
                }
            }
        }
    }
}