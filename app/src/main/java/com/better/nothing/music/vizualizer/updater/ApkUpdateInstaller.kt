package com.better.nothing.music.vizualizer.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.better.nothing.music.vizualizer.R
import java.io.File

object ApkUpdateInstaller {

    private const val TAG = "ApkUpdateInstaller"

    fun install(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            Log.e(TAG, "APK file does not exist or is empty: ${apkFile.absolutePath}")
            Toast.makeText(
                context,
                context.getString(R.string.installation_failed, "APK file missing or empty"),
                Toast.LENGTH_SHORT
            ).show()
            return false
        }

        // Verify package name and signing certificate signature
        if (!verifyApk(context, apkFile)) {
            Log.e(TAG, "APK verification failed. Aborting installation.")
            Toast.makeText(
                context,
                context.getString(R.string.apk_verification_failed),
                Toast.LENGTH_LONG
            ).show()
            return false
        }

        return launchSystemInstaller(context, apkFile)
    }

    private fun verifyApk(context: Context, apkFile: File): Boolean {
        return try {
            val pm = context.packageManager
            val archiveFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }

            val pkgInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, archiveFlags)
            if (pkgInfo == null) {
                Log.e(TAG, "Failed to parse APK archive info")
                return false
            }

            if (pkgInfo.packageName != context.packageName) {
                Log.e(TAG, "Package name mismatch: APK is '${pkgInfo.packageName}', expected '${context.packageName}'")
                return false
            }

            val currentAppInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }

            val apkSignatures = extractSignatures(pkgInfo)
            val appSignatures = extractSignatures(currentAppInfo)

            if (apkSignatures.isEmpty() || appSignatures.isEmpty()) {
                Log.e(TAG, "Failed to extract signing certificates for comparison")
                return false
            }

            val signaturesMatch = apkSignatures.any { apkSig ->
                appSignatures.any { appSig -> apkSig.contentEquals(appSig) }
            }

            if (!signaturesMatch) {
                Log.e(TAG, "Signing certificate mismatch between update APK and installed app!")
                return false
            }

            true
        } catch (e: Exception) {
            Log.e(TAG, "APK verification threw exception", e)
            false
        }
    }

    private fun extractSignatures(packageInfo: PackageInfo): List<ByteArray> {
        val list = mutableListOf<ByteArray>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo
            if (signingInfo != null) {
                val signatures = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                signatures?.forEach { list.add(it.toByteArray()) }
            }
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures?.forEach { list.add(it.toByteArray()) }
        }
        return list
    }

    private fun launchSystemInstaller(context: Context, apkFile: File): Boolean {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch Android's package installer", e)
            Toast.makeText(
                context,
                context.getString(R.string.installation_failed, e.message),
                Toast.LENGTH_SHORT
            ).show()
            return false
        }
    }
}
