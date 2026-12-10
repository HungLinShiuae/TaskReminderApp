package com.example.taskreminderapp

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import android.widget.ArrayAdapter
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class EditActivity : AppCompatActivity() {

    private lateinit var editTaskName: EditText
    private lateinit var editTaskContent: EditText
    private lateinit var spinnerTime: Spinner
    private lateinit var btnSave: Button

    //在此儲存每個選項對應的實際秒數
    private val reminderValues = (30..300 step 30).toList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_edit)

        editTaskName = findViewById(R.id.editTaskName)
        editTaskContent = findViewById(R.id.editContent)
        spinnerTime = findViewById(R.id.spinner)
        btnSave = findViewById(R.id.bt_storeTaskList)

        // 建立spinner選項
        val timeOptions = ArrayList<String>()

        for(seconds in reminderValues){
            val minutes = seconds / 60
            val remainingSeconds = seconds % 60

            if(minutes == 0){
                timeOptions.add("${remainingSeconds}秒")
            } else if (remainingSeconds == 0){
                timeOptions.add("${minutes}分鐘")
            } else {
                timeOptions.add("${minutes}分鐘 ${remainingSeconds}秒")
            }
        }

        // 建立 ArrayAdapter(spinner)
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            timeOptions
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spinnerTime.adapter = adapter

        //「儲存」按鈕的事件
        btnSave.setOnClickListener {

            val taskName = editTaskName.text.toString().trim()
            val taskContent = editTaskContent.text.toString()

            if(taskName.isEmpty() && taskContent.isEmpty()){
                Toast.makeText(
                    this,
                    "請輸入任務名稱、任務內容",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener

            } else if(taskName.isEmpty()){
                Toast.makeText(
                    this,
                    "請輸入任務名稱",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener

            } else if(taskContent.isEmpty()){
                Toast.makeText(
                    this,
                    "請輸入任務內容",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            // 在此取得spinner選擇的秒數
            val position = spinnerTime.selectedItemPosition
            val reminderSeconds = reminderValues[position]

            val bundle = Bundle()
            bundle.putString(TASK_NAME, taskName)
            bundle.putString(TASK_CONTENT, taskContent)
            bundle.putInt(TASK_TIME, reminderSeconds)

            val resultIntent = Intent()
            resultIntent.putExtras(bundle)

            setResult(Activity.RESULT_OK, resultIntent)

            Toast.makeText(
                this,
                "任務已儲存",
                Toast.LENGTH_SHORT
            ).show()

            finish()
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }
}