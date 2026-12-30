package com.smartpantry.chef.ui.screens

import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

@Composable
internal fun ReceiptCamera(
    modifier: Modifier,
    onPhoto: (Uri) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val preview = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
    val imageCapture = remember { ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
    DisposableEffect(context, lifecycle) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                val useCase = Preview.Builder().build().apply {
                    setSurfaceProvider(preview.surfaceProvider)
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA,
                    useCase, imageCapture)
            }.onFailure { onError("Kamera önizlemesi açılamadı: ${it.localizedMessage ?: "Tekrar dene."}") }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            if (providerFuture.isDone) runCatching { providerFuture.get().unbindAll() }
        }
    }
    Box(modifier) {
        AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())
        Button(onClick = {
            val outputDir = File(context.cacheDir, "scanner_photos").apply { mkdirs() }
            val photoFile = File.createTempFile("receipt_", ".jpg", outputDir)
            val fileUri = FileProvider.getUriForFile(context, "${context.packageName}.scannerprovider", photoFile)
            imageCapture.takePicture(ImageCapture.OutputFileOptions.Builder(photoFile).build(),
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                        onPhoto(fileUri)
                    }
                    override fun onError(exception: ImageCaptureException) {
                        onError("Fotoğraf çekilemedi: ${exception.localizedMessage}")
                    }
                })
        }, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)
            .size(84.dp), shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White)) {
            Text("●", fontSize = 42.sp, color = Color(0xFFEA681F))
        }
    }
}
