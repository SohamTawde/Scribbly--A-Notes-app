package com.example.notes.ui.components

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

@Composable
fun OcrScannerDialog(
    onDismiss: () -> Unit,
    onTextScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val provider = remember { ProcessCameraProvider.getInstance(context) }
    val preview = remember { androidx.camera.core.Preview.Builder().build() }
    var disposed by remember { mutableStateOf(false) }
    
    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }
    var isProcessing by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = provider
                        
                        cameraProviderFuture.addListener({
                            if (disposed) return@addListener
                            val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull()
                            if (cameraProvider == null) {
                                android.widget.Toast.makeText(ctx,"Camera unavailable",android.widget.Toast.LENGTH_SHORT).show()
                                onDismiss()
                                return@addListener
                            }
                            preview.setSurfaceProvider(previewView.surfaceProvider)
                            imageCapture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .build()
                                
                            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                            
                            try {
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    cameraSelector,
                                    preview,
                                    imageCapture
                                )
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(ctx,"Cannot open the camera",android.widget.Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                ) {
                    Text("Close", color = MaterialTheme.colorScheme.primary)
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Extracting Text...", color = MaterialTheme.colorScheme.onBackground)
                    } else {
                        Button(
                            onClick = {
                                val currentCapture = imageCapture ?: return@Button
                                isProcessing = true
                                
                                val photoFile = File(context.cacheDir, "ocr_${System.currentTimeMillis()}.jpg")
                                val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                                
                                currentCapture.takePicture(
                                    outputOptions,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                            val savedUri = Uri.fromFile(photoFile)
                                            processImageWithMlKit(context, savedUri) { text ->
                                                photoFile.delete()
                                                if (disposed) return@processImageWithMlKit
                                                isProcessing = false
                                                if (text.isNotBlank()) {
                                                    onTextScanned(text)
                                                    onDismiss()
                                                } else {
                                                    android.widget.Toast.makeText(context,"No text detected. Try again.",android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            isProcessing = false
                                            photoFile.delete()
                                        }
                                    }
                                )
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.size(72.dp)
                        ) {
                            Text("SCAN")
                        }
                    }
                }
            }
        }
    }
    
    DisposableEffect(Unit) {
        onDispose {
            disposed = true
            if (provider.isDone) runCatching {
                provider.get().unbind(preview)
                imageCapture?.let { provider.get().unbind(it) }
            }
        }
    }
}

internal fun processImageWithMlKit(context: Context, imageUri: Uri, onComplete: (String) -> Unit) {
    try {
        val image = InputImage.fromFilePath(context, imageUri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        
        recognizer.process(image)
            .addOnCompleteListener { recognizer.close() }
            .addOnSuccessListener { visionText ->
                onComplete(visionText.text.trim())
            }
            .addOnFailureListener { e ->
                Log.e("MLKit", "Text recognition failed", e)
                onComplete("")
            }
    } catch (e: Exception) {
        Log.e("MLKit", "Failed to load image", e)
        onComplete("")
    }
}
