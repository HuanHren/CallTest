package com.huanhren.calltest

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    companion object {
        private const val PERMISSION_REQUEST_CODE = 1001
        private const val DATE_PATTERN = "yyyy-MM-dd HH:mm:ss"
    }

    private lateinit var repository: CallLogRepository

    private lateinit var statusText: TextView
    private lateinit var selectionText: TextView
    private lateinit var numberInput: EditText
    private lateinit var dateInput: EditText
    private lateinit var durationInput: EditText
    private lateinit var typeSpinner: Spinner
    private lateinit var callList: ListView

    private var records: List<CallRecord> = emptyList()
    private var selectedRecordId: Long? = null

    private val typeOptions = listOf(
        "呼入" to CallLog.Calls.INCOMING_TYPE,
        "呼出" to CallLog.Calls.OUTGOING_TYPE,
        "未接" to CallLog.Calls.MISSED_TYPE,
        "拒接" to CallLog.Calls.REJECTED_TYPE,
    )

    private val dateFormat: SimpleDateFormat
        get() = SimpleDateFormat(DATE_PATTERN, Locale.getDefault()).apply {
            isLenient = false
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        repository = CallLogRepository(contentResolver)
        bindViews()
        setupTypeSpinner()
        setupActions()
        clearSelection()
        renderPermissionState()

        if (hasReadPermission()) {
            refreshRecords()
        }
    }

    private fun bindViews() {
        statusText = findViewById(R.id.statusText)
        selectionText = findViewById(R.id.selectionText)
        numberInput = findViewById(R.id.numberInput)
        dateInput = findViewById(R.id.dateInput)
        durationInput = findViewById(R.id.durationInput)
        typeSpinner = findViewById(R.id.typeSpinner)
        callList = findViewById(R.id.callList)
    }

    private fun setupTypeSpinner() {
        typeSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            typeOptions.map { it.first },
        )
    }

    private fun setupActions() {
        findViewById<Button>(R.id.requestPermissionButton).setOnClickListener {
            requestCallLogPermissions()
        }

        findViewById<Button>(R.id.refreshButton).setOnClickListener {
            refreshRecords()
        }

        findViewById<Button>(R.id.addButton).setOnClickListener {
            if (!hasWritePermission()) {
                toast("没有 WRITE_CALL_LOG 权限，无法写入系统通话记录")
                return@setOnClickListener
            }
            val draft = parseDraft() ?: return@setOnClickListener
            repository.insert(draft)
                .onSuccess { inserted ->
                    toast("已写入系统通话记录，id=${inserted.id}")
                    clearSelection()
                    refreshRecords()
                }
                .onFailure { showOperationError("新增失败", it) }
        }

        findViewById<Button>(R.id.updateButton).setOnClickListener {
            val id = selectedRecordId
            if (id == null) {
                toast("请先点选一条记录")
                return@setOnClickListener
            }
            if (!hasWritePermission()) {
                toast("没有 WRITE_CALL_LOG 权限，无法修改")
                return@setOnClickListener
            }
            val draft = parseDraft() ?: return@setOnClickListener
            repository.update(id, draft)
                .onSuccess { changed ->
                    if (changed) {
                        toast("记录已修改并回读验证")
                        refreshRecords()
                    } else {
                        toast("系统 Provider 没有修改这条记录")
                    }
                }
                .onFailure { showOperationError("修改失败", it) }
        }

        findViewById<Button>(R.id.deleteButton).setOnClickListener {
            val id = selectedRecordId
            if (id == null) {
                toast("请先点选一条记录")
                return@setOnClickListener
            }
            if (!hasWritePermission()) {
                toast("没有 WRITE_CALL_LOG 权限，无法删除")
                return@setOnClickListener
            }
            AlertDialog.Builder(this)
                .setTitle("删除系统通话记录")
                .setMessage("确定删除 id=$id？此操作会直接修改系统 CallLog。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除") { _, _ ->
                    repository.delete(id)
                        .onSuccess { deleted ->
                            if (deleted) {
                                toast("已删除")
                                clearSelection()
                                refreshRecords()
                            } else {
                                toast("没有记录被删除")
                            }
                        }
                        .onFailure { showOperationError("删除失败", it) }
                }
                .show()
        }

        findViewById<Button>(R.id.clearSelectionButton).setOnClickListener {
            clearSelection()
        }

        callList.setOnItemClickListener { _, _, position, _ ->
            records.getOrNull(position)?.let(::selectRecord)
        }
    }

    private fun requestCallLogPermissions() {
        requestPermissions(
            arrayOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.WRITE_CALL_LOG,
            ),
            PERMISSION_REQUEST_CODE,
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            renderPermissionState()
            if (hasReadPermission()) refreshRecords()
        }
    }

    private fun refreshRecords() {
        renderPermissionState()
        if (!hasReadPermission()) {
            records = emptyList()
            callList.adapter = ArrayAdapter(
                this,
                android.R.layout.simple_list_item_1,
                listOf("没有 READ_CALL_LOG 权限"),
            )
            return
        }

        repository.listRecent(100)
            .onSuccess { loaded ->
                records = loaded
                val lines = loaded.map { record ->
                    val time = dateFormat.format(Date(record.dateMillis))
                    "#${record.id}  ${typeLabel(record.type)}\n${record.number.ifBlank { "(空号码)" }}  ·  ${record.durationSeconds}s  ·  $time"
                }
                callList.adapter = ArrayAdapter(
                    this,
                    android.R.layout.simple_list_item_1,
                    if (lines.isEmpty()) listOf("系统通话记录为空") else lines,
                )
            }
            .onFailure { showOperationError("读取失败", it) }
    }

    private fun selectRecord(record: CallRecord) {
        selectedRecordId = record.id
        selectionText.text = "当前：编辑系统记录 #${record.id}"
        numberInput.setText(record.number)
        dateInput.setText(dateFormat.format(Date(record.dateMillis)))
        durationInput.setText(record.durationSeconds.toString())
        val typeIndex = typeOptions.indexOfFirst { it.second == record.type }
        if (typeIndex >= 0) typeSpinner.setSelection(typeIndex)
    }

    private fun clearSelection() {
        selectedRecordId = null
        selectionText.text = "当前：新建记录"
        numberInput.setText("")
        dateInput.setText(dateFormat.format(Date()))
        durationInput.setText("0")
        typeSpinner.setSelection(0)
    }

    private fun parseDraft(): CallDraft? {
        val number = numberInput.text.toString().trim()
        if (number.isBlank()) {
            toast("请输入电话号码")
            return null
        }

        val dateText = dateInput.text.toString().trim()
        val dateMillis = try {
            dateFormat.parse(dateText)?.time ?: error("无法解析日期")
        } catch (_: Exception) {
            toast("日期格式必须是 $DATE_PATTERN")
            return null
        }

        val duration = durationInput.text.toString().trim().toLongOrNull()
        if (duration == null || duration < 0) {
            toast("通话时长必须是 0 或正整数秒")
            return null
        }

        val type = typeOptions.getOrNull(typeSpinner.selectedItemPosition)?.second
            ?: CallLog.Calls.INCOMING_TYPE

        return CallDraft(
            number = number,
            dateMillis = dateMillis,
            durationSeconds = duration,
            type = type,
        )
    }

    private fun renderPermissionState() {
        statusText.text = buildString {
            append("Android SDK ${Build.VERSION.SDK_INT}  ·  ")
            append("READ_CALL_LOG=")
            append(if (hasReadPermission()) "已授权" else "未授权")
            append("  ·  WRITE_CALL_LOG=")
            append(if (hasWritePermission()) "已授权" else "未授权")
            append("\nProvider: ")
            append(CallLog.Calls.CONTENT_URI)
            if (!hasWritePermission()) {
                append("\n若系统拒绝 WRITE_CALL_LOG，说明当前安装方式不具备受限权限；下一阶段再接 Root/系统角色通道。")
            }
        }
    }

    private fun hasReadPermission(): Boolean =
        checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    private fun hasWritePermission(): Boolean =
        checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    private fun typeLabel(type: Int): String = when (type) {
        CallLog.Calls.INCOMING_TYPE -> "呼入"
        CallLog.Calls.OUTGOING_TYPE -> "呼出"
        CallLog.Calls.MISSED_TYPE -> "未接"
        CallLog.Calls.REJECTED_TYPE -> "拒接"
        CallLog.Calls.BLOCKED_TYPE -> "拦截"
        else -> "类型$type"
    }

    private fun showOperationError(prefix: String, throwable: Throwable) {
        val message = "$prefix：${throwable::class.java.simpleName}: ${throwable.message.orEmpty()}"
        statusText.text = message + "\n\n" + statusText.text
        toast(message)
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
