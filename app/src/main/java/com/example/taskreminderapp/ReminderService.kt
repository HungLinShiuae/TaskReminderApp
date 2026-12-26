
package com.example.taskreminderapp

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log

class ReminderService : Service() {

    companion object {

        const val EXTRA_TASK_ID = "extra_task_id"
        // 任務資料
        const val TASK_NAME = "extra_task_name"
        const val TASK_CONTENT = "extra_task_content"
        const val TASK_TIME = "extra_task_time"

        // Service 操作指令
        const val ACTION_DELAY = "com.example.taskreminderapp.DELAY"
        const val ACTION_FINISH = "com.example.taskreminderapp.FINISH"

        // 傳送倒數與 Toast
        const val ACTION_TICK = "com.example.taskreminderapp.TICK"
        const val ACTION_TOAST = "com.example.taskreminderapp.TOAST"

        // 任務到期廣播
        const val ACTION_EXPIRED = "com.example.taskreminderapp.EXPIRED"

        const val EXTRA_REMAINING_SECONDS = "extra_remaining_seconds"
        const val EXTRA_MESSAGE = "extra_message"
    }

    // 每個任務的倒數資料
    private data class TaskTimer(
        val taskId: String,
        val taskName: String,
        val taskContent: String,
        val duration: Long,
        var endTime: Long,
        var previousRemaining: Long,
        var nextHourlyReminderAt: Long,
        val remindedMinuteMilestones: MutableSet<Int> = mutableSetOf(),
        val remindedSecondMilestones: MutableSet<Int> = mutableSetOf(),
        var isExpired: Boolean = false
    )

    private val activeTasks = HashMap<String, TaskTimer>()

    private val handler = Handler(Looper.getMainLooper())

    // 30、15、10、5、1 分鐘提醒
    // 分鐘提醒
    private val minuteMilestones = listOf(
        30 * 60 * 1000,
        15 * 60 * 1000,
        10 * 60 * 1000,
        5 * 60 * 1000,
        1 * 60 * 1000
    )

    // 秒數提醒
    private val secondMilestones = listOf(
        30 * 1000,
        10 * 1000
    )
    override fun onCreate() {
        super.onCreate()
    }

    // 傳送倒數時間
    private fun sendCountdownUpdate(
        task: TaskTimer,
        seconds: Int
    ) {

        // *新增: 在 MainActivity 回到前景後，也能取得最新的倒數秒數
        ReminderState.remainingTimes[task.taskId] = seconds

        val intent = Intent(ACTION_TICK).apply {
            setPackage(packageName)
            putExtra(EXTRA_TASK_ID, task.taskId)
            putExtra(EXTRA_REMAINING_SECONDS, seconds)
        }

        sendBroadcast(intent)
    }

    // 傳送 Toast
    private fun sendToast(
        task: TaskTimer,
        message: String
    ) {
        val intent = Intent(ACTION_TOAST).apply {
            setPackage(packageName)
            putExtra(EXTRA_TASK_ID, task.taskId)
            putExtra(EXTRA_MESSAGE, message)
        }

        sendBroadcast(intent)
    }

    // 傳送任務到期訊息給 MainActivity
    private fun sendExpired(task: TaskTimer) {

        // *新增: 記錄尚未處理的到期任務
        ReminderState.expiredTasks.add(task.taskId)

        val intent = Intent(ACTION_EXPIRED).apply {
            setPackage(packageName)
            putExtra(EXTRA_TASK_ID, task.taskId)
        }

        sendBroadcast(intent)

        Log.d(
            "ReminderService",
            "已傳送任務到期廣播：${task.taskName}"
        )
    }

    // 每秒執行一次倒數
    private val countdownRunnable = object : Runnable {

        override fun run() {

            val now = SystemClock.elapsedRealtime()

            for (task in activeTasks.values) {

                if (task.isExpired) continue

                val remaining = task.endTime - now

                val remainingSeconds = ((remaining + 999) / 1000)
                    .coerceAtLeast(0)
                    .toInt()

                // 更新 MainActivity 倒數
                sendCountdownUpdate(task, remainingSeconds)

                // ==============================
                // ① 任務時間到
                // ==============================
                if (remaining <= 0) {

                    task.isExpired = true

                    // 不再只顯示 Toast
                    // 改由 MainActivity 顯示 AlertDialog
                    sendExpired(task)

                    Log.d(
                        "ReminderService",
                        "任務時間到：${task.taskName}"
                    )

                    continue
                }

                // 更新 Logcat
                Log.d(
                    "ReminderService",
                    "${task.taskName} 剩餘 $remainingSeconds 秒"
                )

                // ==============================
                // ② 小時提醒：超過一小時，每小時提醒
                // ==============================
                if (
                    remaining > 60 * 60 * 1000L &&
                    now >= task.nextHourlyReminderAt
                ) {
                    sendToast(
                        task,
                        "任務「${task.taskName}」還有 ${remainingSeconds / 3600} 小時！"
                    )

                    task.nextHourlyReminderAt =
                        now + 60 * 60 * 1000L
                }

                // ==============================
                // ③ 分鐘提醒：30、15、10、5、1 分鐘
                // ==============================
                for (milestone in minuteMilestones) {
                    if (
                        task.previousRemaining > milestone &&
                        remaining <= milestone &&
                        task.remindedMinuteMilestones.add(milestone)
                    ) {
                        sendToast(
                            task,
                            "任務「${task.taskName}」剩餘 ${milestone / 60000} 分鐘！"
                        )
                    }
                }

                // ==============================
                // ④ 秒數提醒：30、10 秒
                // ==============================
                for (milestone in secondMilestones) {
                    if (
                        task.previousRemaining > milestone &&
                        remaining <= milestone &&
                        task.remindedSecondMilestones.add(milestone)
                    ) {
                        sendToast(
                            task,
                            "任務「${task.taskName}」剩餘 ${milestone / 1000} 秒！"
                        )
                    }
                }

                task.previousRemaining = remaining
            }

            // 還有未到期任務才繼續執行
            if (activeTasks.values.any { !it.isExpired }) {
                handler.postDelayed(this, 1000)
            }
        }
    }

    // 接收 MainActivity 的任務或操作指令
    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        val taskId = intent?.getStringExtra(EXTRA_TASK_ID)
            ?: return START_NOT_STICKY

        when (intent.action) {

            // ==============================
            // 重新倒數
            // ==============================
            ACTION_DELAY -> {

                val task = activeTasks[taskId]

                if (task != null) {

                    val now = SystemClock.elapsedRealtime()

                    task.endTime = now + task.duration
                    task.previousRemaining = task.duration
                    task.nextHourlyReminderAt =
                        now + 60 * 60 * 1000L

                    task.remindedMinuteMilestones.clear()
                    task.remindedSecondMilestones.clear()
                    task.isExpired = false

                    // *新增: 任務成功延後，應清除原本的到期紀錄
                    ReminderState.expiredTasks.remove(taskId)

                    Log.d(
                        "ReminderService",
                        "${task.taskName} 已延後相同時間"
                    )

                    startCountdown()
                }
            }

            // ==============================
            // 結束任務
            // ==============================
            ACTION_FINISH -> {

                activeTasks.remove(taskId)

                // *新增: 結束任務時，應清除原本的到期紀錄
                ReminderState.expiredTasks.remove(taskId)
                // *
                ReminderState.expiredTasks.remove(taskId)

                Log.d(
                    "ReminderService",
                    "已結束任務：$taskId"
                )

                if (activeTasks.values.any { !it.isExpired }) {
                    startCountdown()
                } else {
                    handler.removeCallbacks(countdownRunnable)
                }
            }

            // ==============================
            // 新增或更新任務
            // ==============================
            else -> {

                val taskName =
                    intent.getStringExtra(TASK_NAME) ?: ""

                val taskContent =
                    intent.getStringExtra(TASK_CONTENT) ?: ""

                val taskTime =
                    intent.getIntExtra(TASK_TIME, 0)

                if (taskName.isBlank() || taskTime <= 0) {
                    return START_NOT_STICKY
                }

                val now = SystemClock.elapsedRealtime()
                val duration = taskTime * 1000L

                // 相同 taskId 更新原本任務
                activeTasks[taskId] = TaskTimer(
                    taskId = taskId,
                    taskName = taskName,
                    taskContent = taskContent,
                    duration = duration,
                    endTime = now + duration,
                    previousRemaining = duration,
                    nextHourlyReminderAt =
                        now + 60 * 60 * 1000L
                )

                // *新增: 重新設定倒數時，應清除原本的到期紀錄
                ReminderState.expiredTasks.remove(taskId)

                Log.d(
                    "ReminderService",
                    "收到任務：$taskName，時間：$taskTime 秒，ID：$taskId"
                )

                startCountdown()
            }
        }

        return START_NOT_STICKY
    }

    // 開始或重新開始倒數
    private fun startCountdown() {
        handler.removeCallbacks(countdownRunnable)
        handler.post(countdownRunnable)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        handler.removeCallbacks(countdownRunnable)
        activeTasks.clear()
        super.onDestroy()
    }
}

//package com.example.taskreminderapp
//
//import android.app.Service
//import android.content.Intent
//import android.os.Handler
//import android.os.IBinder
//import android.os.Looper
//import android.os.SystemClock
//import android.util.Log
//
//class ReminderService : Service() {
//
//    companion object {
//        const val EXTRA_TASK_ID = "extra_task_id"
//
//        // Service 操作指令
//        const val ACTION_DELAY = "com.example.taskreminderapp.DELAY"
//        const val ACTION_FINISH = "com.example.taskreminderapp.FINISH"
//
//        // 傳送倒數時間與 Toast 訊息
//        const val ACTION_TICK = "com.example.taskreminderapp.TICK"
//        const val ACTION_TOAST = "com.example.taskreminderapp.TOAST"
//
//        const val EXTRA_REMAINING_SECONDS = "extra_remaining_seconds"
//        const val EXTRA_MESSAGE = "extra_message"
//    }
//
//    // 每個任務的倒數資料
//    private data class TaskTimer(
//        val taskId: String,
//        val taskName: String,
//        val taskContent: String,
//        var endTime: Long,
//        var previousRemaining: Long,
//        var nextHourlyReminderAt: Long,
//        val remindedMilestones: MutableSet<Int> = mutableSetOf(),
//        var lastTenSecondReminder: Int = -1,
//        var isExpired: Boolean = false
//    )
//
//    // 儲存所有進行中的任務
//    private val activeTasks = HashMap<String, TaskTimer>()
//
//    private val handler = Handler(Looper.getMainLooper())
//
//    // 30、15、10、5、1 分鐘提醒門檻（毫秒）
//    private val reminderMilestones = listOf(
//        30 * 60 * 1000,
//        15 * 60 * 1000,
//        10 * 60 * 1000,
//        5 * 60 * 1000,
//        1 * 60 * 1000
//    )
//
//    override fun onCreate() {
//        super.onCreate()
//    }
//
//    // 傳送任務剩餘時間給 MainActivity
//    private fun sendCountdownUpdate(
//        task: TaskTimer,
//        seconds: Int
//    ) {
//        val intent = Intent(ACTION_TICK).apply {
//            setPackage(packageName)
//            putExtra(EXTRA_TASK_ID, task.taskId)
//            putExtra(EXTRA_REMAINING_SECONDS, seconds)
//        }
//
//        sendBroadcast(intent)
//    }
//
//    // 傳送 Toast 訊息給 MainActivity
//    private fun sendToast(
//        task: TaskTimer,
//        message: String
//    ) {
//        val intent = Intent(ACTION_TOAST).apply {
//            setPackage(packageName)
//            putExtra(EXTRA_TASK_ID, task.taskId)
//            putExtra(EXTRA_MESSAGE, message)
//        }
//
//        sendBroadcast(intent)
//    }
//
//    // 每秒執行一次倒數
//    private val countdownRunnable = object : Runnable {
//
//        override fun run() {
//
//            val now = SystemClock.elapsedRealtime()
//
//            for (task in activeTasks.values) {
//
//                // 已到期的任務不再倒數
//                if (task.isExpired) continue
//
//                val remaining = task.endTime - now
//
//                // 剩餘秒數，無條件進位
//                val remainingSeconds = ((remaining + 999) / 1000)
//                    .coerceAtLeast(0)
//                    .toInt()
//
//                // 每秒傳送剩餘時間
//                sendCountdownUpdate(task, remainingSeconds)
//
//                // ==============================
//                // ① 任務時間到
//                // ==============================
//                if (remaining <= 0) {
//
//                    task.isExpired = true
//
//                    sendToast(
//                        task,
//                        "任務「${task.taskName}」時間到了！"
//                    )
//
//                    Log.d(
//                        "ReminderService",
//                        "任務時間到：${task.taskName}"
//                    )
//
//                    continue
//                }
//
//                // ==============================
//                // ② 更新 Logcat
//                // ==============================
//                Log.d(
//                    "ReminderService",
//                    "${task.taskName} 剩餘 $remainingSeconds 秒"
//                )
//
//                // ==============================
//                // ③ 超過一小時：每隔一小時提醒
//                // ==============================
//                if (
//                    remaining > 60 * 60 * 1000L &&
//                    now >= task.nextHourlyReminderAt
//                ) {
//
//                    sendToast(
//                        task,
//                        "任務「${task.taskName}」還有 ${remainingSeconds / 60} 分鐘。"
//                    )
//
//                    task.nextHourlyReminderAt =
//                        now + 60 * 60 * 1000L
//                }
//
//                // ==============================
//                // ④ 30、15、10、5、1 分鐘提醒
//                // ==============================
//                for (milestone in reminderMilestones) {
//
//                    if (
//                        task.previousRemaining > milestone &&
//                        remaining <= milestone &&
//                        task.remindedMilestones.add(milestone)
//                    ) {
//
//                        val minutes = milestone / 60000
//
//                        sendToast(
//                            task,
//                            "任務「${task.taskName}」剩餘 $minutes 分鐘！"
//                        )
//                    }
//                }
//
//                // ==============================
//                // ⑤ 最後 10 秒，每秒提醒
//                // ==============================
//                if (
//                    remainingSeconds in 1..10 &&
//                    remainingSeconds != task.lastTenSecondReminder
//                ) {
//
//                    task.lastTenSecondReminder = remainingSeconds
//
//                    sendToast(
//                        task,
//                        "任務「${task.taskName}」剩餘 $remainingSeconds 秒！"
//                    )
//                }
//
//                // 記錄本次剩餘時間
//                task.previousRemaining = remaining
//            }
//
//            // 只要還有未到期任務，就繼續倒數
//            if (activeTasks.values.any { !it.isExpired }) {
//                handler.postDelayed(this, 1000)
//            }
//        }
//    }
//
//    // 接收 MainActivity 傳來的任務或操作指令
//    override fun onStartCommand(
//        intent: Intent?,
//        flags: Int,
//        startId: Int
//    ): Int {
//
//        val taskId = intent?.getStringExtra(EXTRA_TASK_ID)
//            ?: return START_NOT_STICKY
//
//        when (intent.action) {
//
//            // ==============================
//            // 延後 5 分鐘
//            // ==============================
//            ACTION_DELAY -> {
//
//                val task = activeTasks[taskId]
//
//                if (task != null) {
//
//                    val now = SystemClock.elapsedRealtime()
//
//                    task.endTime = now + 5 * 60 * 1000L
//                    task.previousRemaining = 5 * 60 * 1000L
//                    task.nextHourlyReminderAt =
//                        now + 60 * 60 * 1000L
//
//                    task.remindedMilestones.clear()
//                    task.lastTenSecondReminder = -1
//                    task.isExpired = false
//
//                    Log.d(
//                        "ReminderService",
//                        "${task.taskName} 已延後 5 分鐘"
//                    )
//
//                    startCountdown()
//                }
//            }
//
//            // ==============================
//            // 結束任務
//            // ==============================
//            ACTION_FINISH -> {
//
//                activeTasks.remove(taskId)
//
//                Log.d(
//                    "ReminderService",
//                    "已結束任務：$taskId"
//                )
//
//                if (activeTasks.values.any { !it.isExpired }) {
//                    startCountdown()
//                } else {
//                    handler.removeCallbacks(countdownRunnable)
//                }
//            }
//
//            // ==============================
//            // 新增或更新任務
//            // ==============================
//            else -> {
//
//                val taskName =
//                    intent.getStringExtra(TASK_NAME) ?: ""
//
//                val taskContent =
//                    intent.getStringExtra(TASK_CONTENT) ?: ""
//
//                val taskTime =
//                    intent.getIntExtra(TASK_TIME, 0)
//
//                if (taskName.isBlank() || taskTime <= 0) {
//                    return START_NOT_STICKY
//                }
//
//                val now = SystemClock.elapsedRealtime()
//                val duration = taskTime * 1000L
//
//                // 相同 taskId 更新原本任務
//                activeTasks[taskId] = TaskTimer(
//                    taskId = taskId,
//                    taskName = taskName,
//                    taskContent = taskContent,
//                    endTime = now + duration,
//                    previousRemaining = duration,
//                    nextHourlyReminderAt =
//                        now + 60 * 60 * 1000L
//                )
//
//                Log.d(
//                    "ReminderService",
//                    "收到任務：$taskName，時間：$taskTime 秒，ID：$taskId"
//                )
//
//                startCountdown()
//            }
//        }
//
//        return START_NOT_STICKY
//    }
//
//    // 開始或重新開始倒數
//    private fun startCountdown() {
//        handler.removeCallbacks(countdownRunnable)
//        handler.post(countdownRunnable)
//    }
//
//    override fun onBind(intent: Intent?): IBinder? {
//        return null
//    }
//
//    override fun onDestroy() {
//        handler.removeCallbacks(countdownRunnable)
//        activeTasks.clear()
//        super.onDestroy()
//    }
//}








//package com.example.taskreminderapp
//
//import android.app.Service
//import android.content.Intent
//import android.os.IBinder
//
//class ReminderService : Service() {
//
//    private data class TaskTimer(
//        val taskId: String,       // 任務 ID
//        val taskName: String,     // 任務名稱
//        val taskContent: String,  // 任務內容
//        val endTime: Long         // 預計結束時間
//    )
//
//
//    override fun onBind(intent: Intent): IBinder {
//        TODO("Return the communication channel to the service.")
//    }
//}

