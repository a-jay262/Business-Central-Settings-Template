// file: SettingsEntity.kt
package com.example.settingstemplate.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1, // always 1 → only one record
    val tenantId: String,
    val clientId: String,
    val clientSecret: String,
    val baseUrl: String = "https://api.businesscentral.dynamics.com/v2.0",
    val environment: String = "Sandbox",
    val company: String?= null,
    val companyId: String,
    var saveToPhone: Boolean?= false
)
