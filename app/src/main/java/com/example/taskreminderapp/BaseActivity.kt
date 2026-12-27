package com.example.taskreminderapp

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.widget.Toast

import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat


open class BaseActivity : AppCompatActivity() {

    // 目前正在顯示的 AlertDialog
    private var currentDialog: AlertDialog? = null

    // 從 Notification 指定要顯示的任務
    private var notificationTaskId: String? = null

    // 目前 AlertDialog 所對應的任務 ID
    private var currentDialogTaskId: String? = null

    // 紀錄 Activity 是否處於 Resumed 狀態
    private var resumed = false

    // 紀錄正在重新設定時間的任務
    private var editingTaskId: String? = null

    // ★新增：在目前編輯頁面暫緩顯示的任務
    private val deferredTasks = mutableSetOf<String>()


    // ==========================================
    // 接收重新設定任務時間後的結果
    // ==========================================

    private val reminderEditLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            val taskId = editingTaskId
                ?: return@registerForActivityResult

            editingTaskId = null

            ReminderState.editingTasks.remove(taskId)

            val data = result.data

            if (
                result.resultCode == Activity.RESULT_OK &&
                data != null &&
                data.getStringExtra(TASK_ID) == taskId
            ) {

                val index = ReminderState.tasks.indexOfFirst {
                    it.task_id == taskId
                }

                val oldTask =
                    ReminderState.tasks.getOrNull(index)

                val time =
                    data.getIntExtra(TASK_TIME, 0)

                if (oldTask != null && time >= 30) {

                    // ★修改：使用 Task 的 copy()
                    // 保留原本的 task_id
                    val updatedTask = oldTask.copy(

                        task_name =
                            data.getStringExtra(TASK_NAME)
                                ?: oldTask.task_name,

                        task_content =
                            data.getStringExtra(TASK_CONTENT)
                                ?: oldTask.task_content,

                        task_time = time
                    )

                    // 更新共用任務資料
                    ReminderState.tasks[index] = updatedTask

                    // 移除之前的到期紀錄
                    ReminderState.expiredTasks.remove(taskId)

                    // 更新剩餘倒數時間
                    ReminderState.remainingTimes[taskId] = time
                    // 修改任務後恢復正常倒數
                    ReminderState.pausedTasks.remove(taskId)

                    // 將更新後的任務交給 Service
                    val intent = Intent(
                        this,
                        ReminderService::class.java
                    ).apply {

                        putExtra(
                            ReminderService.EXTRA_TASK_ID,
                            taskId
                        )

                        putExtra(
                            ReminderService.TASK_NAME,
                            updatedTask.task_name
                        )

                        putExtra(
                            ReminderService.TASK_CONTENT,
                            updatedTask.task_content
                        )

                        putExtra(
                            ReminderService.TASK_TIME,
                            time
                        )
                    }

                    ContextCompat.startForegroundService(this, intent)

                    onReminderChanged()
                }
            }

            // 若取消編輯，原本的到期提醒仍然存在
            showNextReminder()
        }


    // ==========================================
    // 接收 ReminderService 的到期廣播
    // ==========================================

    private val reminderReceiver = object : BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: Intent?
            ) {
                when (intent?.action) {
                    // 任務到期：顯示 AlertDialog
                    ReminderService.ACTION_EXPIRED -> {
                        showNextReminder()
                    }
                    // 倒數提醒：顯示 Toast
                    ReminderService.ACTION_TOAST -> {
                        val message =
                            intent.getStringExtra(
                                ReminderService.EXTRA_MESSAGE
                            ) ?: return
                        Toast.makeText(
                            this@BaseActivity,
                            message,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
    }


    // ==========================================
    // Activity 生命週期：onCreate
    // ==========================================

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        editingTaskId =
            savedInstanceState?.getString("reminderEditingId")

        editingTaskId?.let {

            ReminderState.editingTasks.add(it)
        }

        // ★新增：恢復暫緩顯示的任務紀錄
        savedInstanceState
            ?.getStringArrayList("deferredTasks")
            ?.let {

                deferredTasks.addAll(it)
            }
    }


    // ==========================================
    // 保存 Activity 狀態
    // ==========================================

    override fun onSaveInstanceState(outState: Bundle) {

        outState.putString(
            "reminderEditingId",
            editingTaskId
        )

        // ★新增
        outState.putStringArrayList(
            "deferredTasks",
            ArrayList(deferredTasks)
        )

        super.onSaveInstanceState(outState)
    }


    // ==========================================
    // Activity 進入前景時註冊 Receiver
    // ==========================================

    override fun onResume() {

        super.onResume()

        resumed = true

        ReminderState.resumedActivityCount++

        val filter = IntentFilter().apply {

            addAction(ReminderService.ACTION_EXPIRED)

            addAction(ReminderService.ACTION_TOAST)
        }

        ContextCompat.registerReceiver(
            this,
            reminderReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        // 檢查是否有尚未處理的到期任務
        showNextReminder()
    }


    // ==========================================
    // Activity 離開前景時解除 Receiver
    // ==========================================

    override fun onPause() {

        resumed = false

        ReminderState.resumedActivityCount =
            (ReminderState.resumedActivityCount - 1)
                .coerceAtLeast(0)

        unregisterReceiver(reminderReceiver)

        // 關閉目前頁面的 AlertDialog，
        // 但不移除待處理的到期紀錄
        currentDialog?.dismiss()

        currentDialog = null

        currentDialogTaskId = null

        super.onPause()
    }

    // 停止某個任務的倒數（任務本身仍留在列表）
    protected fun stopTimer(taskId: String) {

        val intent = Intent(this, ReminderService::class.java).apply {
            action = ReminderService.ACTION_FINISH
            putExtra(ReminderService.EXTRA_TASK_ID, taskId)
        }
        startService(intent)

        ReminderState.expiredTasks.remove(taskId)
        ReminderState.remainingTimes.remove(taskId)
        ReminderState.pausedTasks.remove(taskId)
    }

    // ==========================================
    // 找出下一個尚未處理的到期任務
    // ==========================================

    private fun showNextReminder() {

        if (
            !resumed ||
            isFinishing ||
            isDestroyed ||
            currentDialog != null ||
            editingTaskId != null
        ) return

        // 找出所有尚未處理的到期任務
        val expiredTasks = ReminderState.tasks.filter {

            it.task_id in ReminderState.expiredTasks &&
                    it.task_id !in ReminderState.editingTasks &&
                    it.task_id !in deferredTasks
        }

        // 優先尋找從 Notification 點擊的任務
        val task = expiredTasks.firstOrNull {
            it.task_id == notificationTaskId
        } ?: expiredTasks.firstOrNull()
        ?: return

        if (task.task_id == notificationTaskId) {
            notificationTaskId = null
        }

        // 如果指定任務已經處理完畢，清除指定紀錄
        if (notificationTaskId !in ReminderState.expiredTasks) {
            notificationTaskId = null
        }

        showTaskDialog(task)
    }


    // ==========================================
    // 顯示任務到期 AlertDialog
    // ==========================================

    private fun showTaskDialog(task: Task) {

        val taskId = task.task_id

        val dialog = AlertDialog.Builder(this)

            .setTitle(task.task_name)

            .setMessage(task.task_content)


            // ==================================
            // 中立按鈕：保留任務（停止倒數）
            // ==================================

            .setNeutralButton("保留任務") { _, _ ->

                stopTimer(taskId)
                onReminderChanged()

                Toast.makeText(this, "任務已保留", Toast.LENGTH_SHORT).show()
            }


            // ==================================
            // 負面按鈕：重新倒數
            // ==================================

            .setNegativeButton("重新倒數") { _, _ ->

                val intent = Intent(
                    this,
                    ReminderService::class.java
                ).apply {
                    action = ReminderService.ACTION_DELAY
                    putExtra(ReminderService.EXTRA_TASK_ID, taskId)
                }

                ReminderState.expiredTasks.remove(taskId)
                ReminderState.remainingTimes[taskId] = task.task_time

                startService(intent)
                onReminderChanged()

                Toast.makeText(this, "已重新倒數", Toast.LENGTH_SHORT).show()
            }
//            // ==================================
//            // 中立按鈕：修改任務時間
//            // ==================================
//
//            .setNeutralButton("修改任務時間") { _, _ ->
//
//                // ★新增：
//                // 若目前已在編輯同一任務，
//                // 不再重新開啟 EditActivity
//                if (isEditingTask(taskId)) {
//
//                    deferredTasks.add(taskId)
//
//                    Toast.makeText(
//                        this,
//                        "請直接在目前頁面重新設定時間",
//                        Toast.LENGTH_SHORT
//                    ).show()
//
//                    return@setNeutralButton
//                }
//
//                // 紀錄正在修改的任務
//                editingTaskId = taskId
//
//                ReminderState.editingTasks.add(taskId)
//
//                val intent = Intent(
//                    this,
//                    EditActivity::class.java
//                ).apply {
//
//                    putExtra(TASK_EDIT, true)
//
//                    putExtra(TASK_ID, taskId)
//
//                    putExtra(TASK_NAME, task.task_name)
//
//                    putExtra(TASK_CONTENT, task.task_content)
//
//                    putExtra(TASK_TIME, task.task_time)
//                }
//
//                reminderEditLauncher.launch(intent)
//            }
//
//
//            // ==================================
//            // 負面按鈕：保留任務
//            // ==================================
//
//            .setNegativeButton("保留任務") { _, _ ->
//
//                val intent = Intent(
//                    this,
//                    ReminderService::class.java
//                ).apply {
//
//                    action = ReminderService.ACTION_DELAY
//
//                    putExtra(
//                        ReminderService.EXTRA_TASK_ID,
//                        taskId
//                    )
//                }
//
//                // 清除到期紀錄
//                ReminderState.expiredTasks.remove(taskId)
//
//                // 更新共用倒數時間
//                ReminderState.remainingTimes[taskId] = task.task_time
//
//                // 通知 Service 重新倒數
//                startService(intent)
//
//                onReminderChanged()
//
//                Toast.makeText(
//                    this,
//                    "已幫你重新倒數",
//                    Toast.LENGTH_SHORT
//                ).show()
//            }


            // ==================================
            // 正面按鈕：結束任務
            // ==================================

            .setPositiveButton("結束任務") { _, _ ->

                val intent = Intent(
                    this,
                    ReminderService::class.java
                ).apply {

                    action = ReminderService.ACTION_FINISH

                    putExtra(
                        ReminderService.EXTRA_TASK_ID,
                        taskId
                    )
                }

                // 從共用 ArrayList 移除任務
                ReminderState.tasks.removeAll {

                    it.task_id == taskId
                }

                // 清除到期紀錄
                ReminderState.expiredTasks.remove(taskId)

                // 清除倒數紀錄
                ReminderState.remainingTimes.remove(taskId)

                // 清除暫停狀態
                ReminderState.pausedTasks.remove(taskId)

                // 通知 Service 結束倒數
                startService(intent)

                onReminderChanged()
            }

            // 防止使用者不小心取消到期提醒
            .setCancelable(false)

            .create()


        currentDialog = dialog
        currentDialogTaskId = taskId

        // 當目前的 AlertDialog 關閉後，
        // 檢查是否還有其他任務到期
        dialog.setOnDismissListener {

            if (currentDialog === dialog) {

                currentDialog = null
                currentDialogTaskId = null
            }

            showNextReminder()
        }

        dialog.show()
        ReminderNotification.cancel(this, taskId)
    }


    // ==========================================
    // 供各個子 Activity 覆寫的函式
    // ==========================================

    // 當任務資料發生改變時呼叫
    protected open fun onReminderChanged() {

    }

    // ★新增：
    // 判斷目前是否正在編輯指定的任務
    protected open fun isEditingTask(
        taskId: String
    ): Boolean {

        return false
    }

    protected fun handleNotificationIntent(intent: Intent) {

        // 確認是否來自 Notification
        if (intent.action !=
            ReminderNotification.ACTION_OPEN_EXPIRED
        ) return

        val taskId = intent.getStringExtra(TASK_ID)  ?: return

        if(taskId !in ReminderState.expiredTasks ||
            ReminderState.tasks.none {
                it.task_id == taskId
            }
        ) {
            ReminderNotification.cancel(this, taskId)
            return
        }

        // 優先顯示使用者點擊的任務
        notificationTaskId = taskId

        deferredTasks.remove(taskId)

        // 若目前顯示的是其他任務，先關閉該對話框
        if (currentDialogTaskId != taskId) {
            currentDialog?.dismiss()
        }

        showNextReminder()
    }
}