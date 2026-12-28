
package com.theunstoppables.scamshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val url: String,

    val threatLevel: String,

    val riskScore: Int,

    val warnings: String,

    val recommendation: String,

    val timestamp: Long = System.currentTimeMillis()
)
