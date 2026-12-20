package com.example.taskreminderapp
//與Task結構有關的三個變數

// 匯入 UUID，用來產生唯一任務 ID
import java.util.UUID
data class Task(
    val task_name:String,
    val task_content:String,
    val task_time:Int,

    // 每次建立新任務時，自動產生唯一 ID
    // 修改任務時使用 copy()，就會保留原本 ID
    val task_id: String = UUID.randomUUID().toString()
)
