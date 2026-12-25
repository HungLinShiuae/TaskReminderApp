package com.example.taskreminderapp

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.*
import android.view.View
import android.widget.AdapterView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class EditActivity : BaseActivity() {

    private lateinit var editTaskName: EditText
    private lateinit var editTaskContent: EditText

    private lateinit var spinnerHour: Spinner
    private lateinit var spinnerMinute: Spinner
    private lateinit var spinnerSecond: Spinner

    private lateinit var btnSave: Button
    private lateinit var tv_Timer: TextView

    // ★新增：記錄是否正在修改原任務
    private var taskId: String? = null
    private var isEditMode = false

    // *新增*
    private val deferredTasks = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_edit)

        editTaskName = findViewById(R.id.editTaskName)
        editTaskContent = findViewById(R.id.editContent)
        btnSave = findViewById(R.id.bt_storeTaskList)
        tv_Timer = findViewById(R.id.tv_Timer)

        spinnerHour = findViewById(R.id.spinnerHour)
        spinnerMinute = findViewById(R.id.spinnerMinute)
        spinnerSecond = findViewById(R.id.spinnerSecond)

        setupSpinner(spinnerHour, 23)
        setupSpinner(spinnerMinute, 59)
        setupSpinner(spinnerSecond, 59)

        // ★新增：判斷是否為修改模式
        isEditMode = intent.getBooleanExtra(TASK_EDIT, false)

        if (isEditMode) {

            // ★新增：讀取原任務資料
            taskId = intent.getStringExtra(TASK_ID)

            editTaskName.setText(intent.getStringExtra(TASK_NAME) ?: "")
            editTaskContent.setText(intent.getStringExtra(TASK_CONTENT) ?: "")

            val time = intent.getIntExtra(TASK_TIME, 30)

            spinnerHour.setSelection(time / 3600)
            spinnerMinute.setSelection((time % 3600) / 60)
            spinnerSecond.setSelection(time % 60)

        } else {

            // 原本設定：新增任務預設30秒
            spinnerHour.setSelection(0)
            spinnerMinute.setSelection(0)
            spinnerSecond.setSelection(30)
        }

        // 儲存按鈕
        btnSave.setOnClickListener {

            val taskName = editTaskName.text.toString().trim()
            val taskContent = editTaskContent.text.toString()

            if (taskName.isEmpty() && taskContent.isEmpty()) {
                Toast.makeText(this, "請輸入任務名稱、任務內容", Toast.LENGTH_SHORT).show()
                return@setOnClickListener

            } else if (taskName.isEmpty()) {
                Toast.makeText(this, "請輸入任務名稱", Toast.LENGTH_SHORT).show()
                return@setOnClickListener

            } else if (taskContent.isEmpty()) {
                Toast.makeText(this, "請輸入任務內容", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 取得 Spinner 選擇的時間
            val hours = spinnerHour.selectedItemPosition
            val minutes = spinnerMinute.selectedItemPosition
            val seconds = spinnerSecond.selectedItemPosition

            // 將時間轉換成秒數
            val reminderSeconds = hours * 3600 + minutes * 60 + seconds

            // 判斷選擇時間是否低於30秒
            if (reminderSeconds < 30) {
                Toast.makeText(this, "提醒時間不得低於30秒!!!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // ★修改：回傳任務資料，並在修改時保留原本 task_id
            val resultIntent = Intent().apply {
                putExtra(TASK_NAME, taskName)
                putExtra(TASK_CONTENT, taskContent)
                putExtra(TASK_TIME, reminderSeconds)

                if (isEditMode && taskId != null) {
                    putExtra(TASK_ID, taskId)
                }
            }

            setResult(Activity.RESULT_OK, resultIntent)

            Toast.makeText(
                this,
                if (isEditMode) "任務已修改" else "任務已儲存",
                Toast.LENGTH_SHORT
            ).show()

            finish()
        }

        // 原本 Spinner 事件監聽器
        val timeListener = object : AdapterView.OnItemSelectedListener {

            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                updateTimer()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        spinnerHour.onItemSelectedListener = timeListener
        spinnerMinute.onItemSelectedListener = timeListener
        spinnerSecond.onItemSelectedListener = timeListener

        updateTimer()
        /*EditActivity.kt
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }*/
    }

    // *新增*
    override fun onReminderChanged() {

        if (isEditMode) {

            val exists = ReminderState.tasks.any {
                it.task_id == taskId
            }

            if (!exists) {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
        }
    }

    // 原本建立 Spinner 選項
    private fun setupSpinner(spinner: Spinner, maxValue: Int) {

        val options = ArrayList<String>()

        for (i in 0..maxValue) {
            options.add(i.toString().padStart(2, '0'))
        }

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            options
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spinner.adapter = adapter
    }

    // 原本即時更新時間
    private fun updateTimer() {

        val hours = spinnerHour.selectedItemPosition
        val minutes = spinnerMinute.selectedItemPosition
        val seconds = spinnerSecond.selectedItemPosition

        tv_Timer.text = String.format(
            "%02d:%02d:%02d",
            hours,
            minutes,
            seconds
        )

        val totalSeconds = hours * 3600 + minutes * 60 + seconds

        if (totalSeconds < 30) {
            tv_Timer.setTextColor(Color.RED)
        } else {
            tv_Timer.setTextColor(Color.parseColor("#808080"))
        }
    }

    // *新增*
    override fun onResume() {
        super.onResume()

        onReminderChanged()
    }

    // *新增*
    override fun isEditingTask(taskId: String): Boolean {
        return isEditMode && this.taskId == taskId
    }
}

//package com.example.taskreminderapp
//
//import android.app.Activity
//import android.content.Intent
//import android.graphics.Color
//import android.os.Bundle
//import android.widget.Button
//import android.widget.EditText
//import android.widget.Spinner
//import android.widget.Toast
//import android.widget.ArrayAdapter
//import android.widget.TextView
//import androidx.activity.enableEdgeToEdge
//import androidx.appcompat.app.AppCompatActivity
//import androidx.core.view.ViewCompat
//import androidx.core.view.WindowInsetsCompat
//import android.widget.AdapterView
//import android.view.View
//
//class EditActivity : AppCompatActivity() {
//
//    private lateinit var editTaskName: EditText
//    private lateinit var editTaskContent: EditText
//
//    private lateinit var spinnerHour: Spinner
//    private lateinit var spinnerMinute: Spinner
//    private lateinit var spinnerSecond: Spinner
//
//    private lateinit var btnSave: Button
//
//    private lateinit var tv_Timer: TextView
//
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        enableEdgeToEdge()
//        setContentView(R.layout.activity_edit)
//
//        editTaskName = findViewById(R.id.editTaskName)
//        editTaskContent = findViewById(R.id.editContent)
//        btnSave = findViewById(R.id.bt_storeTaskList)
//        tv_Timer = findViewById(R.id.tv_Timer)
//        spinnerHour = findViewById(R.id.spinnerHour)
//        spinnerMinute = findViewById(R.id.spinnerMinute)
//        spinnerSecond = findViewById(R.id.spinnerSecond)
//
//        setupSpinner(spinnerHour, 23)
//        setupSpinner(spinnerMinute, 59)
//        setupSpinner(spinnerSecond, 59)
//
//        //設定預設時間為30秒
//        spinnerHour.setSelection(0)
//        spinnerMinute.setSelection(0)
//        spinnerSecond.setSelection(30)
//
//        //「儲存」按鈕的事件
//        btnSave.setOnClickListener {
//
//            val taskName = editTaskName.text.toString().trim()
//            val taskContent = editTaskContent.text.toString()
//
//            if(taskName.isEmpty() && taskContent.isEmpty()){
//                Toast.makeText(
//                    this,
//                    "請輸入任務名稱、任務內容",
//                    Toast.LENGTH_SHORT
//                ).show()
//
//                return@setOnClickListener
//
//            } else if(taskName.isEmpty()){
//                Toast.makeText(
//                    this,
//                    "請輸入任務名稱",
//                    Toast.LENGTH_SHORT
//                ).show()
//
//                return@setOnClickListener
//
//            } else if(taskContent.isEmpty()){
//                Toast.makeText(
//                    this,
//                    "請輸入任務內容",
//                    Toast.LENGTH_SHORT
//                ).show()
//
//                return@setOnClickListener
//            }
//
//            // 在此取得spinner選擇的選項
//            val hours = spinnerHour.selectedItemPosition
//            val minutes = spinnerMinute.selectedItemPosition
//            val seconds = spinnerSecond.selectedItemPosition
//
//            //將選擇的時間轉換成秒數
//            val reminderSeconds = hours * 3600 + minutes * 60 + seconds
//
//            //判斷選擇時間是否低於30秒
//            if(reminderSeconds < 30) {
//                Toast.makeText(
//                    this,
//                    "提醒時間不得低於30秒!!!",
//                    Toast.LENGTH_SHORT
//                ).show()
//
//                return@setOnClickListener
//            }
//
//            val bundle = Bundle()
//            bundle.putString(TASK_NAME, taskName)
//            bundle.putString(TASK_CONTENT, taskContent)
//            bundle.putInt(TASK_TIME, reminderSeconds)
//
//            val resultIntent = Intent()
//            resultIntent.putExtras(bundle)
//
//            setResult(Activity.RESULT_OK, resultIntent)
//
//            Toast.makeText(
//                this,
//                "任務已儲存",
//                Toast.LENGTH_SHORT
//            ).show()
//
//            finish()
//        }
//
//        //spinner事件監聽器
//        val timeListener = object : AdapterView.OnItemSelectedListener {
//
//            override fun onItemSelected(
//                parent: AdapterView<*>?,
//                view: View?,
//                position: Int,
//                id: Long
//            ) {
//                updateTimer()
//            }
//
//            override fun onNothingSelected(parent: AdapterView<*>?) {
//
//            }
//        }
//
//        spinnerHour.onItemSelectedListener = timeListener
//        spinnerMinute.onItemSelectedListener = timeListener
//        spinnerSecond.onItemSelectedListener = timeListener
//
//        updateTimer()
//
//        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
//            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
//            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
//            insets
//        }
//    }
//
//    //建立spinner選項
//    private fun setupSpinner(spinner: Spinner, maxValue: Int){
//        val options = ArrayList<String>()
//
//        for(i in 0..maxValue){
//            options.add(i.toString().padStart(2, '0'))
//        }
//
//        val adapter = ArrayAdapter(
//            this,
//            android.R.layout.simple_spinner_item,
//            options
//        )
//
//        adapter.setDropDownViewResource(
//            android.R.layout.simple_spinner_dropdown_item
//        )
//
//        spinner.adapter = adapter
//    }
//
//    //讀取選項實時更新時間
//    private fun updateTimer() {
//
//        val hours = spinnerHour.selectedItemPosition
//        val minutes = spinnerMinute.selectedItemPosition
//        val seconds = spinnerSecond.selectedItemPosition
//
//        tv_Timer.text = String.format(
//            "%02d:%02d:%02d",
//            hours,
//            minutes,
//            seconds
//        )
//
//        val totalSeconds = hours * 3600 + minutes * 60 + seconds
//
//        if(totalSeconds < 30) {
//            tv_Timer.setTextColor(Color.RED)
//        } else {
//            tv_Timer.setTextColor(Color.BLACK)
//        }
//    }
//}