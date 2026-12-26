package com.example.taskreminderapp

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

object ReminderNotification {

    const val CHANNEL_ID = "tasks_expired"

    const val ACTION_OPEN_EXPIRED = "com.example.taskreminderapp.OPEN_EXPIRED"

    // 建立通知頻道
    fun createChannel(context: Context) {

        val channel = NotificationChannel(
            CHANNEL_ID,
            "任務到期提醒",
            NotificationManager.IMPORTANCE_HIGH
        )

        channel.description = "任務倒數結束時發送提醒"

        val manager =
            context.getSystemService(NotificationManager::class.java)

        manager.createNotificationChannel(channel)
    }

    //發送任務到期通知
    fun showExpired(
        context: Context,
        taskId: String,
        taskName: String,
        taskContent: String
    ) {
        createChannel(context)

        // 檢查 Android 13 以上的通知權限
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        // 設定點擊通知後的行為
        val intent = Intent(
            context,
            MainActivity::class.java
        ).apply {
            action = ACTION_OPEN_EXPIRED

            putExtra(TASK_ID, taskId)

            // 使不同任務擁有不同的 PendingIntent
            data = Uri.Builder()
                .scheme("taskreminder")
                .authority("expired")
                .appendPath(taskId)
                .build()

            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        // 設定通知的外觀
        val notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("任務「$taskName」已到期")
                .setContentText(taskContent)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText(taskContent)
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

        val manager =
            context.getSystemService(NotificationManager::class.java)

        // 每一筆任務擁有獨立的通知
        manager.notify(taskId, 1, notification)
    }

    // 移除指定任務的通知
    fun cancel(context: Context, taskId: String) {

        val manager =
            context.getSystemService(NotificationManager::class.java)

        manager.cancel(taskId, 1)
    }
}