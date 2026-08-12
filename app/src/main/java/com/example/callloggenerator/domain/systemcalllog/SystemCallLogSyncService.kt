package com.example.callloggenerator.domain.systemcalllog

import com.example.callloggenerator.data.dao.SystemCallLogSyncDao
import com.example.callloggenerator.data.entity.SystemCallLogSyncEntity
import com.example.callloggenerator.data.systemcalllog.SystemCallLogRepository
import com.example.callloggenerator.data.systemcalllog.toGeneratedCall
import com.example.callloggenerator.domain.model.CallLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SystemCallLogSyncInfo(
    val systemUri: String,
    val fingerprint: String,
    val syncedAt: Long
)

class SystemCallLogSyncService(
    private val repository: SystemCallLogRepository,
    private val syncDao: SystemCallLogSyncDao,
    private val nowProvider: () -> Long = System::currentTimeMillis
) {
    fun observeSync(localRecordId: Long): Flow<SystemCallLogSyncInfo?> =
        syncDao.observeByLocalRecordId(localRecordId).map { it?.toDomain() }

    suspend fun syncOne(record: CallLog): SystemCallLogWriteResult {
        syncDao.getByLocalRecordId(record.id)?.let {
            return SystemCallLogWriteResult.AlreadySynced(it.systemUri)
        }
        val phoneAccount = repository.resolvePhoneAccount(record.simSlot)
        val result = repository.writeAndVerify(record.toGeneratedCall(), phoneAccount)
        val insertedUri = when (result) {
            is SystemCallLogWriteResult.Success -> result.uri
            is SystemCallLogWriteResult.VerificationFailed -> result.uri
            else -> null
        }
        if (insertedUri != null) {
            val trackingFailure = runCatching {
                syncDao.insert(
                    SystemCallLogSyncEntity(
                        localRecordId = record.id,
                        systemUri = insertedUri,
                        fingerprint = record.systemFingerprint(),
                        syncedAt = nowProvider()
                    )
                )
            }.exceptionOrNull()
            if (trackingFailure != null) {
                repository.deleteTrackedUri(insertedUri)
                return SystemCallLogWriteResult.UnknownError(
                    "系统记录已写入但本地同步标记保存失败，已尝试回滚：${trackingFailure.message}"
                )
            }
        }
        return result
    }

    suspend fun deleteSynced(localRecordId: Long): SystemCallLogDeleteResult {
        val sync = syncDao.getByLocalRecordId(localRecordId)
            ?: return SystemCallLogDeleteResult.NotTracked
        return when (val result = repository.deleteTrackedUri(sync.systemUri)) {
            SystemCallLogDeleteResult.Success -> {
                syncDao.delete(sync)
                result
            }
            else -> result
        }
    }

    suspend fun inspect(): SystemCallLogCapability = repository.inspectCapability()
}

private fun SystemCallLogSyncEntity.toDomain() = SystemCallLogSyncInfo(
    systemUri = systemUri,
    fingerprint = fingerprint,
    syncedAt = syncedAt
)
