package com.uniplan.app.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.backup.BackupManager
import com.uniplan.app.backup.RestoreResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

data class BackupUiState(
    val restoreMessage: String? = null,
    val isSuccess: Boolean = false,
    val isLoading: Boolean = false
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupManager: BackupManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    /** Tên tệp gợi ý cho hộp thoại "Lưu thành". */
    fun suggestedFileName(): String = "uniplan-backup-${LocalDate.now()}.json"

    /** Ghi dữ liệu ra tệp người dùng chọn qua hộp thoại hệ thống (Storage Access Framework). */
    fun exportTo(uri: Uri) = runWithLoading {
        val json = backupManager.exportJson()
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                ?: error("Không mở được tệp để ghi")
        }
        BackupUiState(isSuccess = true, restoreMessage = "Đã lưu tệp sao lưu")
    }

    fun restoreFrom(uri: Uri) = runWithLoading {
        val json = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: error("Không đọc được tệp")
        }
        when (val res = backupManager.restoreJson(json)) {
            is RestoreResult.Success -> BackupUiState(isSuccess = true, restoreMessage = "Đã khôi phục thành công ${res.itemCount} mục")
            is RestoreResult.Error -> BackupUiState(isSuccess = false, restoreMessage = res.message)
        }
    }

    private fun runWithLoading(block: suspend () -> BackupUiState) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, restoreMessage = null) }
            _uiState.value = runCatching { block() }.getOrElse {
                BackupUiState(isSuccess = false, restoreMessage = it.message ?: "Đã có lỗi xảy ra")
            }
        }
    }
}
