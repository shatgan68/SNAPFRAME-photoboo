package com.snapframe.photoboo

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

private val Burgundy = Color(0xFF3B0718)
private val DarkBurgundy = Color(0xFF270813)
private val Velvet = Color(0xFF16040B)
private val Gold = Color(0xFFDDB86B)
private val Cream = Color(0xFFF7EBD5)

enum class HoleShape { Rectangle, Rounded, Oval, Heart }

data class PhotoHole(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val shape: HoleShape = HoleShape.Rectangle
)

data class PhotoTemplate(
    val id: String,
    val name: String,
    val holes: List<PhotoHole>,
    val customArtwork: Uri? = null
)

private fun builtIns() = listOf(
    PhotoTemplate("classic", "Classic Photo Strip", listOf(PhotoHole(.12f,.07f,.88f,.27f),PhotoHole(.12f,.29f,.88f,.49f),PhotoHole(.12f,.51f,.88f,.71f),PhotoHole(.12f,.73f,.88f,.93f))),
    PhotoTemplate("double", "Double Photo Strip", listOf(PhotoHole(.08f,.08f,.46f,.92f),PhotoHole(.54f,.08f,.92f,.92f))),
    PhotoTemplate("vertical", "Four-Photo Vertical Strip", listOf(PhotoHole(.12f,.06f,.88f,.25f),PhotoHole(.12f,.27f,.88f,.46f),PhotoHole(.12f,.48f,.88f,.67f),PhotoHole(.12f,.69f,.88f,.88f))),
    PhotoTemplate("grid", "Two-by-Two Photo Grid", listOf(PhotoHole(.07f,.07f,.48f,.48f),PhotoHole(.52f,.07f,.93f,.48f),PhotoHole(.07f,.52f,.48f,.93f),PhotoHole(.52f,.52f,.93f,.93f))),
    PhotoTemplate("portrait", "Four-Photo Portrait Card", listOf(PhotoHole(.08f,.07f,.48f,.47f),PhotoHole(.52f,.07f,.92f,.47f),PhotoHole(.08f,.51f,.48f,.91f),PhotoHole(.52f,.51f,.92f,.91f))),
    PhotoTemplate("vintage", "Vintage Booth", listOf(PhotoHole(.10f,.09f,.90f,.31f),PhotoHole(.10f,.36f,.90f,.58f),PhotoHole(.10f,.63f,.90f,.85f))),
    PhotoTemplate("minimal", "Minimalist White Frame", listOf(PhotoHole(.10f,.09f,.90f,.31f),PhotoHole(.10f,.36f,.90f,.58f),PhotoHole(.10f,.63f,.90f,.85f))),
    PhotoTemplate("burgundy", "Burgundy and Gold Frame", listOf(PhotoHole(.08f,.08f,.46f,.46f),PhotoHole(.54f,.08f,.92f,.46f),PhotoHole(.08f,.54f,.46f,.92f),PhotoHole(.54f,.54f,.92f,.92f))),
    PhotoTemplate("polaroid", "Polaroid Collection", listOf(PhotoHole(.09f,.09f,.46f,.38f),PhotoHole(.54f,.09f,.91f,.38f),PhotoHole(.09f,.62f,.46f,.91f),PhotoHole(.54f,.62f,.91f,.91f))),
    PhotoTemplate("celebration", "Celebration Photo Frame", listOf(PhotoHole(.07f,.08f,.46f,.47f),PhotoHole(.54f,.08f,.93f,.47f),PhotoHole(.07f,.53f,.46f,.92f),PhotoHole(.54f,.53f,.93f,.92f)))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Gold, secondary = Gold, background = Velvet, surface = DarkBurgundy, onPrimary = Velvet, onBackground = Cream, onSurface = Cream)) {
                SnapFrameApp()
            }
        }
    }
}

private enum class Screen { Welcome, Library, Camera, Editor, Settings }

@Composable
private fun SnapFrameApp() {
    val context = LocalContext.current
    var screen by remember { mutableStateOf(Screen.Welcome) }
    var template by remember { mutableStateOf(builtIns().first()) }
    val photos = remember { mutableStateMapOf<Int, Uri>() }
    val savedTemplates = remember { mutableStateListOf<PhotoTemplate>() }
    var countdown by remember { mutableIntStateOf(3) }
    var replacementIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) { savedTemplates.addAll(loadTemplates(context)) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val index = replacementIndex ?: photos.keys.maxOrNull()?.plus(1) ?: 0
            photos[index.coerceAtMost(template.holes.lastIndex.coerceAtLeast(0))] = uri
            replacementIndex = null
        }
    }
    val framePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val local = persistArtwork(context, uri)
            template = PhotoTemplate("custom-${System.currentTimeMillis()}", "Imported Frame", detectHoles(context, local), local)
            photos.clear()
            screen = Screen.Editor
        }
    }

    when (screen) {
        Screen.Welcome -> WelcomeScreen(
            onStart = { screen = Screen.Library },
            onTemplates = { screen = Screen.Library },
            onGallery = { replacementIndex = null; photoPicker.launch(imageRequest()) },
            onSettings = { screen = Screen.Settings }
        )
        Screen.Library -> LibraryScreen(
            templates = builtIns() + savedTemplates,
            onBack = { screen = Screen.Welcome },
            onImport = { framePicker.launch(imageRequest()) },
            onUse = { template = it; photos.clear(); screen = Screen.Camera }
        )
        Screen.Camera -> CameraScreen(
            template = template,
            photos = photos,
            countdown = countdown,
            onBack = { screen = Screen.Library },
            onDone = { screen = Screen.Editor },
            onGallery = { replacementIndex = null; photoPicker.launch(imageRequest()) }
        )
        Screen.Editor -> EditorScreen(
            template = template,
            photos = photos,
            onBack = { screen = Screen.Camera },
            onReplace = { index -> replacementIndex = index; photoPicker.launch(imageRequest()) },
            onSave = { holes ->
                template = template.copy(holes = holes)
                saveTemplate(context, template)
                if (savedTemplates.none { it.id == template.id }) savedTemplates.add(template)
            },
            onExport = { exportComposition(context, template, photos) }
        )
        Screen.Settings -> SettingsScreen(countdown, { countdown = it }, { screen = Screen.Welcome })
    }
}

private fun imageRequest() = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

@Composable
private fun Header(title: String, onBack: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Cream)
            }
        }
        Text(title, Modifier.weight(1f), color = Gold, textAlign = TextAlign.Center, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 23.sp)
        if (onBack != null) Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun WelcomeScreen(onStart: () -> Unit, onTemplates: () -> Unit, onGallery: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Velvet).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("SNAPFRAME", color = Gold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 38.sp)
        Text("Your memories, beautifully framed.", color = Cream, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
        Surface(Modifier.fillMaxWidth().height(180.dp), shape = RoundedCornerShape(24.dp), color = DarkBurgundy) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("PHOTO BOOTH", color = Gold, fontWeight = FontWeight.Bold)
                Text("10", color = Cream, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 52.sp)
                Text("beautiful frame designs", color = Cream)
            }
        }
        Spacer(Modifier.height(22.dp))
        Button(onStart, Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Velvet)) {
            Text("STEP INSIDE", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
        WelcomeButton("START A NEW SESSION", onStart)
        WelcomeButton("BROWSE TEMPLATES", onTemplates)
        WelcomeButton("MY TEMPLATES", onTemplates)
        WelcomeButton("GALLERY IMPORT", onGallery)
        WelcomeButton("SETTINGS", onSettings)
        Text("OFFLINE · PRIVATE · INSTANT", color = Gold, fontSize = 10.sp, modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable
private fun WelcomeButton(text: String, action: () -> Unit) {
    OutlinedButton(
        onClick = action,
        modifier = Modifier.fillMaxWidth().padding(top = 7.dp).height(50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Burgundy, contentColor = Cream)
    ) { Text(text) }
}

@Composable
private fun LibraryScreen(
    templates: List<PhotoTemplate>,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onUse: (PhotoTemplate) -> Unit
) {
    Column(Modifier.fillMaxSize().background(Velvet)) {
        Header("TEMPLATE LIBRARY", onBack)
        Button(onImport, Modifier.fillMaxWidth().padding(horizontal = 12.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Velvet)) {
            Text("IMPORT YOUR OWN FRAME")
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(templates) { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth().aspectRatio(.72f).clickable { onUse(item) },
                    shape = RoundedCornerShape(18.dp),
                    color = DarkBurgundy
                ) {
                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        TemplateArtwork(item, Modifier.weight(1f).fillMaxWidth())
                        Text(item.name, color = Cream, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text("${item.holes.size} photo spaces", color = Gold, fontSize = 10.sp)
                        Text("USE TEMPLATE", color = Cream, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateArtwork(template: PhotoTemplate, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val image = remember(template.customArtwork) {
        template.customArtwork?.let { uri ->
            try { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }
            catch (_: Exception) { null }
        }
    }

    @Composable
    private fun CameraScreen(
        template: PhotoTemplate,
        photos: MutableMap<Int, Uri>,
        countdown: Int,
        onBack: () -> Unit,
        onDone: () -> Unit,
        onGallery: () -> Unit
    ) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
        var facing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
        var previewView by remember { mutableStateOf<PreviewView?>(null) }
        var remaining by remember { mutableStateOf<Int?>(null) }
        var message by remember { mutableStateOf("") }
        var permissionGranted by remember {
            mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED)
        }

        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            permissionGranted = it
            if (!it) message = "Camera permission is required."
        }
        LaunchedEffect(Unit) { if (!permissionGranted) permission.launch(Manifest.permission.CAMERA) }

        LaunchedEffect(previewView, facing, permissionGranted) {
            val view = previewView ?: return@LaunchedEffect
            if (!permissionGranted) return@LaunchedEffect
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                val provider = future.get()
                try {
                    provider.unbindAll()
                    val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.Builder().requireLensFacing(facing).build(), preview, capture)
                } catch (_: Exception) { message = "Camera unavailable on this device." }
            }, ContextCompat.getMainExecutor(context))
        }

        fun capturePhoto() {
            if (photos.size >= template.holes.size) {
                onDone()
                return
            }
            val index = photos.size.coerceIn(0, template.holes.lastIndex)
            val file = File(context.cacheDir, "capture-${System.currentTimeMillis()}.jpg")
            val options = ImageCapture.OutputFileOptions.Builder(file).build()
            capture.takePicture(options, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                    photos[index] = Uri.fromFile(file)
                    message = "PHOTO ${photos.size} OF ${template.holes.size}"
                    if (photos.size == template.holes.size) onDone()
                }
                override fun onError(error: ImageCaptureException) { message = "Capture failed: ${error.message}" }
            })
        }

        LaunchedEffect(remaining) {
            val count = remaining ?: return@LaunchedEffect
            if (count > 0) {
                message = count.toString()
                delay(1000)
                remaining = count - 1
            } else {
                remaining = null
                capturePhoto()
            }
        }

        Column(Modifier.fillMaxSize().background(Velvet)) {
            Header(if (message.toIntOrNull() != null) message else "PHOTO ${photos.size + 1} OF ${template.holes.size}", onBack)
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
                if (permissionGranted) {
                    AndroidView(
                        factory = { ctx -> PreviewView(ctx).also { previewView = it; it.scaleType = PreviewView.ScaleType.FILL_CENTER } },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("Allow camera access to start your photo session.", color = Cream, modifier = Modifier.align(Alignment.Center))
                }
                if (remaining != null && remaining!! > 0) {
                    Text("$remaining", color = Gold, fontSize = 88.sp, modifier = Modifier.align(Alignment.Center))
                }
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onGallery) { Icon(Icons.Filled.PhotoLibrary, "Choose from gallery", tint = Cream) }
                FloatingActionButton(
                    onClick = { if (countdown == 0) capturePhoto() else remaining = countdown },
                    shape = CircleShape,
                    containerColor = Gold,
                    contentColor = Velvet
                ) { Icon(Icons.Filled.CameraAlt, "Take photo") }
                IconButton(onClick = { facing = if (facing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK }) {
                    Icon(Icons.Filled.Cameraswitch, "Switch camera", tint = Cream)
                }
            }
            if (message.startsWith("Capture failed") || message.startsWith("Camera unavailable")) {
                Text(message, color = Gold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }

    @Composable
    private fun EditorScreen(
        template: PhotoTemplate,
        photos: MutableMap<Int, Uri>,
        onBack: () -> Unit,
        onReplace: (Int) -> Unit,
        onSave: (List<PhotoHole>) -> Unit,
        onExport: () -> Unit
    ) {
        val holes = remember(template.id) { mutableStateListOf<PhotoHole>().also { it.addAll(template.holes) } }
        var active by remember { mutableIntStateOf(0) }
        var selectedShape by remember { mutableStateOf(HoleShape.Rectangle) }
        var notice by remember { mutableStateOf("") }

        Column(Modifier.fillMaxSize().background(Velvet).verticalScroll(rememberScrollState())) {
            Header("PHOTO REVIEW", onBack)
            TemplateArtwork(template.copy(holes = holes), Modifier.fillMaxWidth().height(430.dp).padding(16.dp))
            Text("PHOTO SLOTS", color = Gold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                holes.forEachIndexed { index, _ ->
                    FilterChip(active == index, { active = index }, label = { Text("PHOTO ${index + 1}") })
                }
            }

            @Composable
            private fun SettingsScreen(countdown: Int, onChange: (Int) -> Unit, onBack: () -> Unit) {
                Column(Modifier.fillMaxSize().background(Velvet)) {
                    Header("SETTINGS", onBack)
                    Column(Modifier.padding(18.dp)) {
                        Text("DEFAULT COUNTDOWN", color = Gold, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0,3,5,10).forEach { value ->
                                FilterChip(countdown == value, { onChange(value) }, label = { Text(if (value == 0) "OFF" else "${value}s") })
                            }
                        }
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = DarkBurgundy) {
                            Column(Modifier.padding(16.dp)) {
                                Text("SAVE LOCATION", color = Gold, fontWeight = FontWeight.Bold)
                                Text("Pictures/SnapFrame", color = Cream)
                                Text("EXPORT FORMAT", color = Gold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                                Text("High-quality JPEG", color = Cream)
                                Text("SNAPFRAME 1.0 · Offline photo booth", color = Gold, modifier = Modifier.padding(top = 20.dp))
                            }
                        }
                    }
                }
            }

            private fun persistArtwork(context: Context, source: Uri): Uri {
                val file = File(context.filesDir, "frame-${System.currentTimeMillis()}.image")
                context.contentResolver.openInputStream(source)?.use { input ->
                    FileOutputStream(file).use { output -> input.copyTo(output) }
                } ?: throw IllegalArgumentException("Couldn't read selected artwork")
                return Uri.fromFile(file)
            }

            private fun decode(context: Context, uri: Uri, maxSize: Int = 2400): Bitmap? {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                var sample = 1
                while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) sample *= 2
                return context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            }

            private fun detectHoles(context: Context, uri: Uri): List<PhotoHole> {
                val bitmap = decode(context, uri, 1000) ?: return fourSlots()
                val width = 100
                val height = (bitmap.height * (width.toFloat() / bitmap.width)).toInt().coerceIn(1, 400)
                val small = Bitmap.createScaledBitmap(bitmap, width, height, true)
                val alphaPixels = mutableListOf<Pair<Int, Int>>()
                for (y in 0 until height) for (x in 0 until width) {
                    val color = small.getPixel(x, y)
                    if ((color ushr 24) < 24) alphaPixels.add(x to y)
                }
                small.recycle()
                bitmap.recycle()

                if (alphaPixels.size < width * height / 50) return fourSlots()
                val minX = alphaPixels.minOf { it.first }
                val maxX = alphaPixels.maxOf { it.first } + 1
                val minY = alphaPixels.minOf { it.second }
                val maxY = alphaPixels.maxOf { it.second } + 1
                if ((maxX-minX).toFloat()/width > .85f && (maxY-minY).toFloat()/height > .85f) return fourSlots()
                return listOf(PhotoHole(minX.toFloat()/width,minY.toFloat()/height,maxX.toFloat()/width,maxY.toFloat()/height))
            }

            private fun fourSlots() = listOf(
                PhotoHole(.10f,.08f,.90f,.27f), PhotoHole(.10f,.30f,.90f,.49f),
                PhotoHole(.10f,.52f,.90f,.71f), PhotoHole(.10f,.74f,.90f,.93f)
            )

            private fun saveTemplate(context: Context, template: PhotoTemplate) {
                val folder = File(context.filesDir, "templates").apply { mkdirs() }
                val json = JSONObject().apply {
                    put("id", template.id)
                    put("name", template.name)
                    put("artwork", template.customArtwork?.toString() ?: "")
                    put("holes", JSONArray().apply {
                        template.holes.forEach { hole ->
                            put(JSONObject().apply {
                                put("left", hole.left.toDouble())
                                put("top", hole.top.toDouble())
                                put("right", hole.right.toDouble())
                                put("bottom", hole.bottom.toDouble())
                                put("shape", hole.shape.name)
                            })
                        }
                    })
                }
                File(folder, "${template.id}.json").writeText(json.toString())
            }

            private fun loadTemplates(context: Context): List<PhotoTemplate> {
                val folder = File(context.filesDir, "templates")
                return folder.listFiles { file -> file.extension == "json" }.orEmpty().mapNotNull { file ->
                    try {
                        val json = JSONObject(file.readText())
                        val array = json.getJSONArray("holes")
                        val holes = (0 until array.length()).map { index ->
                            val item = array.getJSONObject(index)
                            PhotoHole(
                                item.getDouble("left").toFloat(),
                                item.getDouble("top").toFloat(),
                                item.getDouble("right").toFloat(),
                                item.getDouble("bottom").toFloat(),
                                runCatching { HoleShape.valueOf(item.optString("shape")) }.getOrDefault(HoleShape.Rectangle)
                            )
                        }
                        val artwork = json.optString("artwork", "")
                        PhotoTemplate(json.getString("id"), json.getString("name"), holes, artwork.takeIf { it.isNotBlank() }?.let(Uri::parse))
                    } catch (_: Exception) { null }
                }
            }

            private fun exportComposition(context: Context, template: PhotoTemplate, photos: Map<Int, Uri>) {
                val width = 1200
                val height = 1800
                val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = NativeCanvas(result)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                paint.color = android.graphics.Color.rgb(247,235,213)
                canvas.drawColor(paint.color)

                template.customArtwork?.let { artwork ->
                    decode(context, artwork, max(width,height))?.let { bitmap ->
                        canvas.drawBitmap(bitmap, null, android.graphics.Rect(0,0,width,height), paint)
                        bitmap.recycle()
                    }
                }

                template.holes.forEachIndexed { index, hole ->
                    val uri = photos[index] ?: return@forEachIndexed
                    val photo = decode(context, uri, 4000) ?: return@forEachIndexed
                    val target = android.graphics.RectF(hole.left*width,hole.top*height,hole.right*width,hole.bottom*height)
                    val scale = max(target.width()/photo.width,target.height()/photo.height)
                    val cropW = target.width()/scale
                    val cropH = target.height()/scale
                    val src = android.graphics.Rect(
                        ((photo.width-cropW)/2).toInt().coerceAtLeast(0),
                        ((photo.height-cropH)/2).toInt().coerceAtLeast(0),
                        ((photo.width+cropW)/2).toInt().coerceAtMost(photo.width),
                        ((photo.height+cropH)/2).toInt().coerceAtMost(photo.height)
                    )
                    val path = android.graphics.Path().apply {
                        when (hole.shape) {
                            HoleShape.Oval -> addOval(target, android.graphics.Path.Direction.CW)
                            HoleShape.Rounded -> addRoundRect(target,target.width().coerceAtMost(target.height())*.12f,target.width().coerceAtMost(target.height())*.12f,android.graphics.Path.Direction.CW)
                            else -> addRect(target, android.graphics.Path.Direction.CW)
                        }
                    }
                    val save = canvas.save()
                    canvas.clipPath(path)
                    canvas.drawBitmap(photo,src,target,paint)
                    canvas.restoreToCount(save)
                    photo.recycle()
                }

                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME,"SNAPFRAME_${System.currentTimeMillis()}.jpg")
                    put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg")
                    if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/SnapFrame")
                }
                val output = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values)
                if (output != null) {
                    context.contentResolver.openOutputStream(output)?.use { result.compress(Bitmap.CompressFormat.JPEG,95,it) }
                }
                result.recycle()
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ onReplace(active) }, Modifier.weight(1f)) { Text("REPLACE PHOTO") }
                OutlinedButton({ holes.add(PhotoHole(.1f,.1f,.9f,.3f,selectedShape)); notice = "Space added" }, Modifier.weight(1f)) { Text("ADD SPACE") }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                HoleShape.entries.forEach { shape ->
                    FilterChip(selectedShape == shape, {
                        selectedShape = shape
                        if (active in holes.indices) holes[active] = holes[active].copy(shape = shape)
                    }, label = { Text(shape.name) })
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    if (active in holes.indices) {
                        holes.removeAt(active)
                        active = active.coerceAtMost(holes.lastIndex.coerceAtLeast(0))
                        notice = "Space deleted"
                    }
                }, Modifier.weight(1f)) { Text("DELETE SPACE") }
                OutlinedButton({ onSave(holes.toList()); notice = "Template saved" }, Modifier.weight(1f)) { Text("SAVE TEMPLATE") }
            }
            if (notice.isNotEmpty()) Text(notice, Modifier.fillMaxWidth(), color = Gold, textAlign = TextAlign.Center)
            Button(onExport, Modifier.fillMaxWidth().padding(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Velvet)) {
                Text("SAVE FINISHED PHOTO")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    Canvas(modifier) {
        val base = when (template.id) {
            "minimal" -> Color.White
            "celebration" -> Color(0xFF8F1739)
            else -> DarkBurgundy
        }
        drawRect(base)
        image?.let { drawImage(it.asImageBitmap(), dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())) }
        template.holes.forEachIndexed { index, hole ->
            val topLeft = androidx.compose.ui.geometry.Offset(size.width * hole.left, size.height * hole.top)
            val extent = androidx.compose.ui.geometry.Size(size.width * (hole.right - hole.left), size.height * (hole.bottom - hole.top))
            drawRect(Color(0xAA271522), topLeft, extent)
            drawRect(Gold.copy(alpha = .85f), topLeft, extent, style = Stroke(2.dp.toPx()))
            drawCircle(Gold, radius = 7.dp.toPx(), center = topLeft + androidx.compose.ui.geometry.Offset(10.dp.toPx(), 10.dp.toPx()))
        }
    }
}
