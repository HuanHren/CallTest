package com.example.callloggenerator.ui.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.callloggenerator.CallLogApplication
import com.example.callloggenerator.data.backup.BackupManager
import com.example.callloggenerator.data.backup.ImportPreview
import com.example.callloggenerator.data.backup.ImportStrategy
import com.example.callloggenerator.data.backup.PreparedImport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DataOperationState {
    data object Idle : DataOperationState
    data class Loading(val message: String) : DataOperationState
    data class Success(val message: String) : DataOperationState
    data class Error(val message: String) : DataOperationState
}

data class DataManagementUiState(
    val operation: DataOperationState = DataOperationState.Idle,
    val preview: ImportPreview? = null,
    val strategy: ImportStrategy = ImportStrategy.APPEND
) {
    val isWorking: Boolean get() = operation is DataOperationState.Loading
}

class DataManagementViewModel(
    private val backupManager: BackupManager
) : ViewModel() {
    private val mutableState = MutableStateFlow(DataManagementUiState())
    val uiState: StateFlow<DataManagementUiState> = mutableState.asStateFlow()
    private var preparedImport: PreparedImport? = null

    fun exportTo(uri: Uri) = launchOnce("正在导出…") {
        val count = backupManager.exportTo(uri)
        update { copy(operation = DataOperationState.Success("已导出 $count 条记录")) }
    }

    fun previewImport(uri: Uri) = launchOnce("正在解析并校验 JSON…") {
        val prepared = backupManager.previewImport(uri)
        preparedImport = prepared
        update {
            copy(
                operation = DataOperationState.Success("文件校验完成，请确认导入策略"),
                preview = prepared.preview,
                strategy = ImportStrategy.APPEND
            )
        }
    }

    fun setStrategy(strategy: ImportStrategy) = update { copy(strategy = strategy) }

    fun confirmImport() = launchOnce("正在事务导入…") {
        val prepared = requireNotNull(preparedImport) { "请先选择并校验 JSON 文件" }
        val strategy = mutableState.value.strategy
        val result = backupManager.commitImport(prepared, strategy)
        preparedImport = null
        update {
            copy(
                operation = DataOperationState.Success(
                    "已导入 ${result.importedRecords} 条记录，跳过 ${result.skippedDuplicates} 条"
                ),
                preview = null
            )
        }
    }

    fun cancelPreview() {
        if (mutableState.value.isWorking) return
        preparedImport = null
        update { copy(preview = null, operation = DataOperationState.Idle) }
    }

    private fun launchOnce(message: String, operation: suspend () -> Unit) {
        if (mutableState.value.isWorking) return
        update { copy(operation = DataOperationState.Loading(message)) }
        viewModelScope.launch {
            runCatching { operation() }.onFailure { error ->
                update {
                    copy(operation = DataOperationState.Error(error.message ?: "操作失败"))
                }
            }
        }
    }

    private fun update(transform: DataManagementUiState.() -> DataManagementUiState) {
        mutableState.value = mutableState.value.transform()
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = checkNotNull(
                    extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) as CallLogApplication
                return DataManagementViewModel(app.container.backupManager) as T
            }
        }
    }
}
