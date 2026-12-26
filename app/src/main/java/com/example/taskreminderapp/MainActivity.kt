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

class MainActivity : /* *替換* AppCompatActivity() */ BaseActivity() {
    //容器控制
    private lateinit var adapter: TaskAdapter
    //任務陣列
    private lateinit var tv_showWeather: TextView
    private lateinit var rv_showTask: RecyclerView
    private lateinit var bt_newTask: Button
    private val tasks = /* *替換* ArrayList<Task>()*/ ReminderState.tasks
    //時鐘顯示
    private val clockHandler = Handler(Looper.getMainLooper())
    //天氣顯示
    private val weatherHandler = Handler(Looper.getMainLooper())
    //避免同一個任務重複跳出對話方塊
    /* *移除*private val showingDialogs = HashSet<String>()*/
    //Receiver註冊
    private var receiverRegistered = false
    //地點管理
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    //天氣服務程式
    private val weatherHelper = WeatherHelper()
    // 接收從SecActivity修改後回傳的任務資料

    private var currentActivity: Activity? = null
    // 記錄目前在最前面的頁面，讓 AlertDialog 開在該頁面上
    private var selectedTaskId: String? = null
    // 框內任務的 ID
    private var timerState = 0
    // 0 未開始、1 倒數中、2 暫停
    private val defaultTask = Task("無任務", "無內容", 30*60, "default")
    // 沒選任務時使用的 30 分鐘預設任務(不放進列表)

    private val pageTracker = object : android.app.Application.ActivityLifecycleCallbacks {
        // 某個頁面來到最前面時，更新 currentActivity
        override fun onActivityResumed(activity: Activity) { currentActivity = activity }

        // 以下用不到，但介面規定必須實作
        override fun onActivityCreated(a: Activity, b: Bundle?) {}
        override fun onActivityStarted(a: Activity) {}
        override fun onActivityPaused(a: Activity) {}
        override fun onActivityStopped(a: Activity) {}
        override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
        override fun onActivityDestroyed(a: Activity) {}
    }// 監聽 App 內各頁面的狀態變化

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
                    if (taskId == selectedTaskId) showInBox(tasks[index])
                    // 新增的：更新倒數框
//                    sendTaskToService(updatedTask)
                    showingDialogs.remove(taskId)
                    sendTaskToService(updatedTask)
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
                        if (taskId == selectedTaskId) showInBox(tasks[index])
                        // 新增的：更新倒數框
//                        sendTaskToService(updatedTask)
                        showingDialogs.remove(taskId)
                        sendTaskToService(updatedTask)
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
                    //將新任務交給Service
//                    sendTaskToService(newTask)
                }
            }
        }
    //接收ReminderService廣播
    private val taskUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                //更新RecyclerView倒數時間//這段不用
                ReminderService.ACTION_TICK -> {
                    val taskId =
                        intent.getStringExtra(ReminderService.EXTRA_TASK_ID) ?: return
                    val seconds =
                        intent.getIntExtra(
                            ReminderService.EXTRA_REMAINING_SECONDS,
                            0
                        )
//                    adapter.updateRemainingTime(taskId, seconds)

                    if (taskId == selectedTaskId && timerState != 0) {
                        findViewById<android.view.View>(R.id.timerBox)
                            .findViewById<TextView>(R.id.tv_adapterTime).text =
                            String.format("%02d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60)
                    }
                }
                //顯示Toast//這段要減少顯示頻率(每小時->30分鐘->10分鐘->5分鐘->1分鐘->30秒->10秒)
                ReminderService.ACTION_TOAST -> {
                    val message =
                        intent.getStringExtra(ReminderService.EXTRA_MESSAGE) ?: return
                    Toast.makeText(
                        this@MainActivity,
                        message,
                        Toast.LENGTH_SHORT
                    ).show()
                }
                /* *移除*
                //任務到期，顯示AlertDialog
                ReminderService.ACTION_EXPIRED -> {
                    val taskId =
                        intent.getStringExtra(ReminderService.EXTRA_TASK_ID) ?: return
                    if (taskId == selectedTaskId) setState(0)
                    showTaskDialog(taskId)
                }

                 */
            }
        }
    }
    // 主畫面實作
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        //設定主畫面動作元件
        tv_showWeather=findViewById(R.id.tv_showWeather)
        rv_showTask=findViewById(R.id.rv_showTask)
        bt_newTask=findViewById(R.id.bt_newTask)
        //建立定位管理器
        fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(this)
        checkLocationPermission()
        //垂直排列設定
        val linearLayoutManager = LinearLayoutManager(this)
        linearLayoutManager.orientation = LinearLayoutManager.VERTICAL
        rv_showTask.layoutManager = linearLayoutManager

        /* *移除*
        /*測試用任務*/
        showInBox(null)
        val task1 = Task(
            task_name = "測試任務結構",
            task_content = "我看看內容會顯示多長才會被主畫面裁掉",
            task_time = 305
        )
        val task2 = Task(
            task_name = "測試任務結構2",
            task_content = "我看看內容會顯示多長才會被主畫面裁掉",
            task_time = 15
        )
        tasks.add(task1)
        tasks.add(task2)
        */

        //容器變數


        adapter = TaskAdapter(
            tasks,
            taskClickListener = { item -> if (item.task_id != selectedTaskId) showInBox(item) },//短按 (避免點到同一個任務就重置)
//            taskClickListener = { item -> showInBox(item) },        // 短按
            taskLongClickListener = { item ->                       // 長按
                //點擊任務，進入詳細資料頁面
                val i = Intent(this, EditActivity::class.java)
                i.putExtra(TASK_EDIT, true)
                i.putExtra(TASK_ID, item.task_id)
                i.putExtra(TASK_NAME, item.task_name)
                i.putExtra(TASK_CONTENT, item.task_content)
                i.putExtra(TASK_TIME, item.task_time)
                editTaskLauncher.launch(i)
            },
            taskDeletedListener = { item ->                         // 刪除
                if (item.task_id == selectedTaskId) showInBox(null)
            }
        )

//        adapter=TaskAdapter(tasks) { item ->
//            //點擊任務，進入詳細資料頁面
//            val i = Intent(
//                this,
//                SecActivity::class.java
//            )
//            i.putExtra(TASK_ID, item.task_id)
//            i.putExtra(TASK_NAME, item.task_name)
//            i.putExtra(TASK_CONTENT, item.task_content)
//            i.putExtra(TASK_TIME, item.task_time)
//            secTaskLauncher.launch(i)
//        }

        rv_showTask.adapter = adapter
        //新增任務按鈕
        bt_newTask.setOnClickListener {
            val intent = Intent(this, EditActivity::class.java)
            editTaskLauncher.launch(intent)
        }

        /* *移除*
        //將測試任務傳給ReminderService
        for (task in tasks) {
            sendTaskToService(task)
        }
        */

        /*Toast.makeText(
            this,
            "目前有 ${tasks.size} 個任務",
            Toast.LENGTH_SHORT
        ).show()*/

        //註冊Service廣播接收器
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

        application.registerActivityLifecycleCallbacks(pageTracker)
        // 開始監聽 App 內的頁面切換，記錄目前頁面，讓到期對話框能顯示在該頁
        findViewById<android.view.View>(R.id.timerBox)
            .findViewById<android.widget.ImageView>(R.id.iv_adapterDelete)
            .setOnClickListener { onPlayClicked() }
    }

    /* *移除*
    //顯示任務到期對話方塊

    private fun showTaskDialog(taskId: String) {
        val task = tasks.find { it.task_id == taskId }
            ?: if (taskId == defaultTask.task_id) defaultTask else return
        //讓預設任務也能跳對話框

        if (!showingDialogs.add(taskId)) return// 防止重複顯示

        val screen = currentActivity ?: this
        AlertDialog.Builder(screen)
            .setTitle(task.task_name)
            .setMessage(task.task_content)
            // AlertDialog換頁面

            //中立按鈕：修改任務時間
            .setNeutralButton("修改任務時間") { _, _ ->
                val intent = Intent(this, EditActivity::class.java)

                if (taskId != defaultTask.task_id) {//修改時間
                    intent.putExtra(TASK_EDIT, true)
                    intent.putExtra(TASK_ID, task.task_id)
                    intent.putExtra(TASK_NAME, task.task_name)
                    intent.putExtra(TASK_CONTENT, task.task_content)
                    intent.putExtra(TASK_TIME, task.task_time)
                } else {
                    showInBox(null)//新增任務
                }



                if (screen is SecActivity) screen.finish()   // 關掉舊的詳細頁
                editTaskLauncher.launch(intent)
            }
            //負面按鈕：重新倒數
            .setNegativeButton("重新倒數") { _, _ ->
                val intent = Intent(this, ReminderService::class.java).apply {
                    action = ReminderService.ACTION_DELAY
                    putExtra(ReminderService.EXTRA_TASK_ID, task.task_id)
                }
                startService(intent)
                if (taskId == selectedTaskId) setState(1)
                showingDialogs.remove(taskId)

                val minute = task.task_time / 60
                val second = task.task_time % 60
                Toast.makeText(
                    this,
                    "已幫你延後${minute}分${second}秒",
                    Toast.LENGTH_SHORT
                ).show()
            }
            //正面按鈕：結束任務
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
                    if (taskId == selectedTaskId) showInBox(null)
                    adapter.notifyItemRemoved(index)
                }
                if (taskId == defaultTask.task_id) showInBox(null)
                showingDialogs.remove(taskId)

            }

            .setOnCancelListener {
                showingDialogs.remove(taskId)
            }

            .show()
    }
    */

    private fun showInBox(task: Task?) {//將任務清單列入到計時框
        if (timerState != 0) sendAction(ReminderService.ACTION_FINISH)
        setState(0)

        selectedTaskId = task?.task_id
        val box = findViewById<android.view.View>(R.id.timerBox)
        box.findViewById<TextView>(R.id.tv_adapterName).text = task?.task_name ?: "請選擇任務"
        box.findViewById<TextView>(R.id.tv_adapterContent).text = task?.task_content ?: "短按:列入/長按:修改"
        val s = task?.task_time ?: 30 * 60
        box.findViewById<TextView>(R.id.tv_adapterTime).text =
            String.format("%02d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60)
    }

    private fun setState(state: Int) {// 切換狀態和圖示
        timerState = state
        val button = findViewById<android.view.View>(R.id.timerBox)
            .findViewById<android.widget.ImageView>(R.id.iv_adapterDelete)
        button.setImageResource(
            if (state == 1) android.R.drawable.ic_media_pause
            else android.R.drawable.ic_media_play
        )
    }

    private fun sendAction(command: String) { // 傳指令給 Service
        val id = selectedTaskId ?: return
        startService(Intent(this, ReminderService::class.java).apply {
            action = command
            putExtra(ReminderService.EXTRA_TASK_ID, id)
        })
    }

    private fun onPlayClicked() {
        val task = tasks.find { it.task_id == selectedTaskId } ?: defaultTask
        selectedTaskId = task.task_id
        // 找不到選中的任務就用預設任務

        if (task == null) {
            Toast.makeText(this, "請先短按選擇任務", Toast.LENGTH_SHORT).show()
            return
        }
        when (timerState) {
            0 -> { sendTaskToService(task); setState(1) }
            1 -> { sendAction(ReminderService.ACTION_PAUSE); setState(2) }
            2 -> { sendAction(ReminderService.ACTION_RESUME); setState(1) }
        }
    }

    override fun onDestroy() {
        // 停止監聽頁面切換（新增這行）
        application.unregisterActivityLifecycleCallbacks(pageTracker)
        //解除廣播接收器
        if (receiverRegistered) {
            unregisterReceiver(taskUpdateReceiver)
            receiverRegistered = false
        }
        super.onDestroy()
    }

    //將單筆任務傳送至ReminderService
    private fun sendTaskToService(task: Task) {

        // *新增*
        // 清除原本的到期提醒
        ReminderState.expiredTasks.remove(task.task_id)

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
    private val weatherRunnable = object : Runnable {
        override fun run() {
            // 重新取得位置並查詢天氣
            checkLocationPermission()
            // 10分鐘後再次執行
            weatherHandler.postDelayed(
                this,
                10 * 60 * 1000L
            )
        }
    }
    override fun onStart() {
        super.onStart()
        //註冊Service廣播接收器
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(ReminderService.ACTION_TICK)
                addAction(ReminderService.ACTION_TOAST)
                /* *移除* addAction(ReminderService.ACTION_EXPIRED)*/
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
        weatherHandler.removeCallbacks(weatherRunnable)
        weatherHandler.post(weatherRunnable)
    }
    override fun onStop() {
        super.onStop()
        //原本停止時鐘
        clockHandler.removeCallbacks(clockRunnable)
        weatherHandler.removeCallbacks(weatherRunnable)
    }
    // *新增*
    override fun onResume() {

        super.onResume()

        onReminderChanged()
    }
    // *新增*
    override fun onReminderChanged() {

        if (!::adapter.isInitialized) return

        for (task in tasks) {

            val seconds =
                ReminderState.remainingTimes[task.task_id]
                    ?: task.task_time

            adapter.updateRemainingTime(
                task.task_id,
                seconds
            )
        }

        adapter.notifyDataSetChanged()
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
                    tv_showWeather.text = "天氣資料取得失敗"
                }
            }
        }
    }
}