package com.example.callloggenerator

import android.content.Context
import com.example.callloggenerator.data.backup.BackupManager
import com.example.callloggenerator.data.database.CallLogDatabase
import com.example.callloggenerator.data.repository.CallLogRepository
import com.example.callloggenerator.data.repository.OfflineCallLogRepository
import com.example.callloggenerator.data.repository.GenerationPresetRepository
import com.example.callloggenerator.data.repository.OfflineGenerationPresetRepository
import com.example.callloggenerator.domain.generator.CallLogGeneratorService
import com.example.callloggenerator.domain.generator.GeneratedPreviewStore
import com.example.callloggenerator.data.systemcalllog.AndroidSystemCallLogRepository
import com.example.callloggenerator.data.systemcalllog.SystemCallLogRepository
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogSyncService
import com.example.callloggenerator.domain.systemcalllog.BatchSystemCallLogService

interface AppContainer {
    val callLogRepository: CallLogRepository
    val backupManager: BackupManager
    val generatorService: CallLogGeneratorService
    val generationPresetRepository: GenerationPresetRepository
    val generatedPreviewStore: GeneratedPreviewStore
    val systemCallLogRepository: SystemCallLogRepository
    val systemCallLogSyncService: SystemCallLogSyncService
    val batchSystemCallLogService: BatchSystemCallLogService
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val database = CallLogDatabase.getInstance(context)
    override val callLogRepository: CallLogRepository =
        OfflineCallLogRepository(database.callLogDao())
    override val backupManager = BackupManager(context.contentResolver, database)
    override val generatorService = CallLogGeneratorService()
    override val generationPresetRepository: GenerationPresetRepository =
        OfflineGenerationPresetRepository(database.generationPresetDao())
    override val generatedPreviewStore = GeneratedPreviewStore()
    override val systemCallLogRepository: SystemCallLogRepository =
        AndroidSystemCallLogRepository(context.applicationContext)
    override val systemCallLogSyncService = SystemCallLogSyncService(
        systemCallLogRepository,
        database.systemCallLogSyncDao()
    )
    override val batchSystemCallLogService = BatchSystemCallLogService(systemCallLogRepository)
}
