package com.gympr.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

/** Request camera access only after the user starts a scan or records a proof. */
@Composable
fun rememberCameraAction(onError: (String) -> Unit, action: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) action() else onError("Camera access denied. Allow camera access in app settings to try again.")
    }
    return {
        when {
            !context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) ->
                onError("No camera detected on this device.")
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED ->
                action()
            else -> permission.launch(Manifest.permission.CAMERA)
        }
    }
}

@Composable
fun rememberQrScanner(onResult: (String) -> Unit, onError: (String) -> Unit): () -> Unit {
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        // Back and cancellation must never trigger a check-in.
        result.contents?.let(onResult)
    }
    return rememberCameraAction(onError) {
        scanner.launch(ScanOptions().setOrientationLocked(false).setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt("Scan your gym's check-in code").setBeepEnabled(false))
    }
}
