
package com.theunstoppables.scamshield.data.repository

import com.theunstoppables.scamshield.data.local.ScanHistoryDao
import com.theunstoppables.scamshield.data.local.ScanHistoryEntity
import com.theunstoppables.scamshield.detection.UrlAnalysisResult
import com.theunstoppables.scamshield.sms.SmsAnalysisResult
import kotlinx.coroutines.flow.Flow

class ScanHistoryRepository(
    private val scanHistoryDao: ScanHistoryDao
) {
    suspend fun saveScan(result: UrlAnalysisResult) {
        val historyEntry = ScanHistoryEntity(
            url = result.url,
            threatLevel = result.threatLevel.name,
            riskScore = result.riskScore,
            warnings = result.warnings.joinToString("\n"),
            recommendation = result.recommendation
        )
        scanHistoryDao.insertScan(historyEntry)
    }

    suspend fun saveSmsScan(result: SmsAnalysisResult) {
        val historyEntry = ScanHistoryEntity(
            url = "SMS: ${result.message}",
            threatLevel = result.threatLevel.name,
            riskScore = result.riskScore,
            warnings = result.warnings.joinToString("\n"),
            recommendation = result.recommendation
        )
        scanHistoryDao.insertScan(historyEntry)
    }

    fun getAllScans(): Flow<List<ScanHistoryEntity>> =
        scanHistoryDao.getAllScans()

    suspend fun deleteScan(scanId: Int) =
        scanHistoryDao.deleteScan(scanId)

    suspend fun clearHistory() =
        scanHistoryDao.clearHistory()
}