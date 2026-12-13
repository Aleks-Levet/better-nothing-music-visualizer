package com.better.nothing.music.vizualizer.ui

sealed class AppUpdateStatus {
    object Idle : AppUpdateStatus()
    object Checking : AppUpdateStatus()
    data class Available(val version: String, val url: String, val apkUrl: String? = null) : AppUpdateStatus()
    data class Downloading(val progress: Float) : AppUpdateStatus()
    object UpToDate : AppUpdateStatus()
    data class Error(val message: String) : AppUpdateStatus()
}

sealed class LicenseStatus {
    object Loading : LicenseStatus()
    data class Success(val content: String) : LicenseStatus()
    data class Error(val message: String) : LicenseStatus()
}

sealed class ConfigUpdateStatus {
    object Idle : ConfigUpdateStatus()
    object Updating : ConfigUpdateStatus()
    data class Success(val message: String) : ConfigUpdateStatus()
    data class Error(val message: String) : ConfigUpdateStatus()
}
