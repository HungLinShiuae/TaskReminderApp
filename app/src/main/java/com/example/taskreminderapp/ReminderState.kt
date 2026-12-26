package com.example.taskreminderapp

object ReminderState {

    // 所有任務
    val tasks = ArrayList<Task>()

    // 已到期但尚未處理的任務 ID
    val expiredTasks = linkedSetOf<String>()

    // 正在重新設定時間的任務
    val editingTasks = mutableSetOf<String>()

    // 記錄最新倒數時間
    val remainingTimes = HashMap<String, Int>()
    // 記錄目前暫停的任務 ID
    val pausedTasks = mutableSetOf<String>()
    // 紀錄目前處於 Resumed 狀態的 Activity 數量
    var resumedActivityCount = 0
}