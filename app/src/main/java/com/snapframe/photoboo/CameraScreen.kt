package com.snapframe.photoboo

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.io.File

@Composable
internal fun CameraScreen(
    template: PhotoTemplate,
    photos: MutableMap<Int,Uri>,
    countdown: Int,
    retakeSlot: Int?,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onGallery: () -> Unit
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
    var facing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var remaining by remember { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf("") }
    var cameraReady by remember { mutableStateOf(false) }
    var flashAvailable by remember { mutableStateOf(false) }
    var flashEnabled by remember { mutableStateOf(false) }
    var automatic by remember { mutableStateOf(true) }
    var capturing by remember { mutableStateOf(false) }
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionGranted = it
        if (!it) message = "Camera permission is required."
    }
    LaunchedEffect(Unit) { if (!permissionGranted) permission.launch(Manifest.permission.CAMERA) }
    LaunchedEffect(previewView,facing,permissionGranted) {
        val view = previewView ?: return@LaunchedEffect
        if (!permissionGranted) return@LaunchedEffect
        cameraReady = false
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                provider.unbindAll()
                val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                val camera = provider.bindToLifecycle(owner,CameraSelector.Builder().requireLensFacing(facing).build(),preview,capture)
                flashAvailable = camera.cameraInfo.hasFlashUnit()
                if (!flashAvailable) flashEnabled = false
                capture.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                cameraReady = true
            } catch (_: Exception) { message = "Camera unavailable on this device." }
        },ContextCompat.getMainExecutor(context))
    }

    fun takePhoto() {
        if (capturing || !cameraReady) return
        if (retakeSlot == null && photos.size >= template.holes.size) {
            onDone()
            return
        }
        capturing = true
        val slot = (retakeSlot ?: photos.size).coerceIn(0,template.holes.lastIndex.coerceAtLeast(0))
        val file = File(context.cacheDir,"snapframe-${System.currentTimeMillis()}.jpg")
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                    capturing = false
                    photos[slot] = Uri.fromFile(file)
                    message = "PHOTO ${slot+1} OF ${template.holes.size}"
                    if (retakeSlot != null || photos.size == template.holes.size) onDone()
                }
                override fun onError(error: ImageCaptureException) {
                    capturing = false
                    automatic = false
                    remaining = null
                    message = "Capture failed: ${error.message}"
                }
            }
        )
    }

    LaunchedEffect(cameraReady,automatic,photos.size,countdown,template.holes.size,retakeSlot) {
        if (!cameraReady || !automatic || (retakeSlot == null && photos.size >= template.holes.size)) return@LaunchedEffect
        if (countdown == 0) {
            delay(1200)
            if (automatic) takePhoto()
        } else {
            for (seconds in countdown downTo 1) {
                remaining = seconds
                message = seconds.toString()
                delay(1000)
            }
            remaining = null
            if (automatic) takePhoto()
        }
    }

    Column(Modifier.fillMaxSize().background(Velvet)) {
        val shotNumber = retakeSlot?.plus(1) ?: photos.size+1
        Header(if (message.toIntOrNull() != null) message else "PHOTO $shotNumber OF ${template.holes.size}",onBack)
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
            if (permissionGranted) {
                AndroidView(factory = { ctx ->
                    PreviewView(ctx).also { previewView = it; it.scaleType = PreviewView.ScaleType.FILL_CENTER }
                },modifier = Modifier.fillMaxSize())
            } else Text("Allow camera access to start your photo session.",Modifier.align(Alignment.Center),color = Cream)
            if (remaining != null && remaining!! > 0) Text("$remaining",Modifier.align(Alignment.Center),color = Gold,fontSize = 88.sp)
        }
        Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement = Arrangement.SpaceEvenly,verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onGallery) { Icon(Icons.Filled.PhotoLibrary,"Choose from gallery",tint = Cream) }
            IconButton(
                onClick = {
                    flashEnabled = !flashEnabled
                    capture.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                },
                enabled = cameraReady && flashAvailable
            ) {
                Icon(
                    if (flashEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = if (flashEnabled) "Turn flash off" else "Turn flash on",
                    tint = if (flashAvailable && flashEnabled) Gold else Cream
                )
            }
            FloatingActionButton(
                onClick = {
                    if (cameraReady && !capturing) {
                        automatic = false
                        remaining = null
                        takePhoto()
                    }
                },
                shape = CircleShape,
                containerColor = if (cameraReady && !capturing) Gold else DarkBurgundy,
                contentColor = Velvet
            ) { Icon(Icons.Filled.CameraAlt,"Take photo") }
            IconButton(onClick = { facing = if (facing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK }) {
                Icon(Icons.Filled.Cameraswitch,"Switch camera",tint = Cream)
            }
        }
        TextButton(onClick = {
            automatic = !automatic
            remaining = null
        }) {
            Text(if (automatic) "PAUSE AUTO CAPTURE" else "RESUME AUTO CAPTURE",color = Gold)
        }
        if (message.startsWith("Capture failed") || message.startsWith("Camera unavailable")) {
            Text(message,color = Gold,modifier = Modifier.fillMaxWidth(),textAlign = TextAlign.Center)
        }
    }
}
