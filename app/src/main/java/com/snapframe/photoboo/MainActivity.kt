package com.snapframe.photoboo

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executor
import kotlin.math.max
import kotlin.math.min
import org.json.JSONArray
import org.json.JSONObject

private val Burgundy = Color(0xFF3B0718)
private val DarkBurgundy = Color(0xFF270813)
private val Velvet = Color(0xFF16040B)
private val Gold = Color(0xFFDDB86B)
private val Cream = Color(0xFFF7EBD5)

data class PhotoHole(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val shape: HoleShape = HoleShape.Rectangle
)

enum class HoleShape { Rectangle, Rounded, Oval, Heart }

data class PhotoTemplate(
    val id: String,
    val name: String,
    val description: String,
    val holes: List<PhotoHole>,
    val customUri: Uri? = null
)

private fun builtInTemplates() = listOf(
    PhotoTemplate("strip-classic", "Classic Photo Strip", "4 vertical photos", listOf(
        PhotoHole(.12f,.08f,.88f,.28f), PhotoHole(.12f,.30f,.88f,.50f),
        PhotoHole(.12f,.52f,.88f,.72f), PhotoHole(.12f,.74f,.88f,.94f)
    )),
    PhotoTemplate("strip-double", "Double Photo Strip", "2 photo strips", listOf(
        PhotoHole(.08f,.08f,.46f,.92f), PhotoHole(.54f,.08f,.92f,.92f)
    )),
    PhotoTemplate("four-vertical", "Four-Photo Vertical Strip", "4 portraits", listOf(
        PhotoHole(.12f,.06f,.88f,.25f), PhotoHole(.12f,.27f,.88f,.46f),
        PhotoHole(.12f,.48f,.88f,.67f), PhotoHole(.12f,.69f,.88f,.88f)
    )),
    PhotoTemplate("grid", "Two-by-Two Photo Grid", "2 x 2 grid", listOf(
        PhotoHole(.07f,.07f,.48f,.48f), PhotoHole(.52f,.07f,.93f,.48f),
        PhotoHole(.07f,.52f,.48f,.93f), PhotoHole(.52f,.52f,.93f,.93f)
    )),
    PhotoTemplate("portrait-card", "Four-Photo Portrait Card", "portrait card", listOf(
        PhotoHole(.08f,.07f,.48f,.47f), PhotoHole(.52f,.07f,.92f,.47f),
        PhotoHole(.08f,.51f,.48f,.91f), PhotoHole(.52f,.51f,.92f,.91f)
    )),
    PhotoTemplate("vintage", "Vintage Booth", "3 vintage portraits", listOf(
        PhotoHole(.10f,.09f,.90f,.31f), PhotoHole(.10f,.36f,.90f,.58f),
        PhotoHole(.10f,.63f,.90f,.85f)
    )),
    PhotoTemplate("minimal", "Minimalist White Frame", "clean 3 slot frame", listOf(
        PhotoHole(.10f,.09f,.90f,.31f), PhotoHole(.10f,.36f,.90f,.58f),
        PhotoHole(.10f,.63f,.90f,.85f)
    )),
    PhotoTemplate("burgundy-gold", "Burgundy and Gold Frame", "elegant 4 slot frame", listOf(
        PhotoHole(.08f,.08f,.46f,.46f), PhotoHole(.54f,.08f,.92f,.46f),
        PhotoHole(.08f,.54f,.46f,.92f), PhotoHole(.54f,.54f,.92f,.92f)
    )),
    PhotoTemplate("polaroid", "Polaroid Collection", "4 instant photos", listOf(
        PhotoHole(.09f,.09f,.46f,.38f), PhotoHole(.54f,.09f,.91f,.38f),
        PhotoHole(.09f,.62f,.46f,.91f), PhotoHole(.54f,.62f,.91f,.91f)
    )),
    PhotoTemplate("celebration", "Celebration Photo Frame", "party 4 photo frame", listOf(
        PhotoHole(.07f,.08f,.46f,.47f), PhotoHole(.54f,.08f,.93f,.47f),
        PhotoHole(.07f,.53f,.46f,.92f), PhotoHole(.54f,.53f,.93f,.92f)
    ))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold,
                    secondary = Gold,
                    background = Velvet,
                    surface = DarkBurgundy,
                    onPrimary = Velvet,
                    onBackground = Cream,
                    onSurface = Cream
                )
            ) {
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
    var selectedTemplate by remember { mutableStateOf(builtInTemplates().first()) }
    val photos = remember { mutableStateMapOf<Int, Uri>() }
    val customTemplates = remember { mutableStateListOf<PhotoTemplate>() }
    var countdown by remember { mutableStateOf(3) }
    var galleryTargetIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        customTemplates.clear()
        customTemplates.addAll(loadCustomTemplates(context))
    }

    val importTemplate = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val saved = saveImportedTemplate(context, uri)
            val template = PhotoTemplate(
                id = "custom-${System.currentTimeMillis()}",
                name = "My Imported Frame",
                description = "Imported JPG or PNG",
                holes = detectPhotoHoles(context, saved),
                customUri = saved
            )
            customTemplates.add(template)
            selectedTemplate = template
            photos.clear()
            screen = Screen.Editor
        }
    }

    @Composable
    private fun SnapFrameTopBar(title: String, onBack: (() -> Unit)? = null) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Cream)
                }
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                color = Gold,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp
            )
            if (onBack != null) Spacer(modifier = Modifier.width(48.dp))
        }
    }

    @Composable
    private fun WelcomeScreen(
        onStart: () -> Unit,
        onLibrary: () -> Unit,
        onTemplates: () -> Unit,
        onGallery: () -> Unit,
        onSettings: () -> Unit
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Velvet).verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 42.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("SNAPFRAME", color = Gold, fontSize = 38.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                Text("Your memories, beautifully framed.", color = Cream, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth().height(190.dp).padding(bottom = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = DarkBurgundy,
                    tonalElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("PHOTO BOOTH", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("10", color = Cream, fontSize = 52.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                        Text("beautiful frame designs", color = Cream)
                    }
                }

                GoldButton("STEP INSIDE", onStart)
                OutlineButton("START A NEW SESSION", onStart)
                OutlineButton("BROWSE TEMPLATES", onLibrary)
                OutlineButton("MY TEMPLATES", onTemplates)
                OutlineButton("GALLERY IMPORT", onGallery)
                OutlineButton("SETTINGS", onSettings)

                Text("OFFLINE  ·  PRIVATE  ·  INSTANT", color = Gold, fontSize = 10.sp, modifier = Modifier.padding(top = 18.dp))
            }
        }
    }

    @Composable
    private fun GoldButton(text: String, onClick: () -> Unit) {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().height(58.dp).padding(bottom = 8.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Velvet)
        ) {
            Text(text, fontWeight = FontWeight.Bold)
        }
    }

    @Composable
    private fun OutlineButton(text: String, onClick: () -> Unit) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(bottom = 6.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Burgundy, contentColor = Cream)
        ) {
            Text(text)
        }
    }

    @Composable
    private fun LibraryScreen(
        templates: List<PhotoTemplate>,
        onBack: () -> Unit,
        onUse: (PhotoTemplate) -> Unit,
        onImport: () -> Unit
    ) {
        Column(modifier = Modifier.fillMaxSize().background(Velvet)) {
            SnapFrameTopBar("TEMPLATE LIBRARY", onBack)
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                GoldButton("IMPORT YOUR FRAME", onImport)
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(templates) { template ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = DarkBurgundy,
                        modifier = Modifier.fillMaxWidth().aspectRatio(.72f).clickable { onUse(template) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            TemplatePreview(
                                template = template,
                                photos = emptyMap(),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                            Text(template.name, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text(template.description, color = Gold, fontSize = 10.sp)
                        }
                    }
                }

                @Composable
                private fun TemplatePreview(
                    template: PhotoTemplate,
                    photos: Map<Int, Uri>,
                    modifier: Modifier = Modifier
                ) {
                    val context = LocalContext.current
                    val customBitmap = remember(template.customUri) {
                        template.customUri?.let { uri ->
                            try {
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    BitmapFactory.decodeStream(stream)
                                }
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }

                    Canvas(modifier = modifier) {
                        val w = size.width
                        val h = size.height
                        val background = if (template.id.contains("minimal")) Color.White else
                            if (template.id.contains("burgundy")) Color(0xFF270813) else
                                if (template.id.contains("celebration")) Color(0xFFD7B46A) else DarkBurgundy
                        drawRect(background)

                        customBitmap?.let { bitmap ->
                            drawImage(bitmap.asImageBitmap(), dstSize = androidx.compose.ui.unit.IntSize(w.toInt(), h.toInt()))
                        }

                        template.holes.forEachIndexed { index, hole ->
                            val left = w * hole.left
                            val top = h * hole.top
                            val holeWidth = w * (hole.right - hole.left)
                            val holeHeight = h * (hole.bottom - hole.top)
                            val rect = Rect(left, top, left + holeWidth, top + holeHeight)
                            drawRoundRect(
                                color = if (hole.shape == HoleShape.Rounded) Color(0x55FFFFFF) else Color(0x66270A16),
                                topLeft = rect.topLeft,
                                size = rect.size,
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                    if (hole.shape == HoleShape.Rounded) holeWidth.coerceAtMost(holeHeight) * .12f else 0f
                                )
                            )
                            drawRect(
                                color = Color(0x66DDB86B),
                                topLeft = rect.topLeft,
                                size = rect.size,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }

                @Composable
                private fun CameraScreen(
                    template: PhotoTemplate,
                    photos: MutableMap<Int, Uri>,
                    countdown: Int,
                    onBack: () -> Unit,
                    onComplete: () -> Unit,
                    onGalleryImport: () -> Unit
                ) {
                    val context = LocalContext.current
                    val lifecycleOwner = LocalLifecycleOwner.current
                    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
                    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
                    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
                    var countdownRemaining by remember { mutableStateOf<Int?>(null) }
                    var status by remember { mutableStateOf("PHOTO ${photos.size + 1} OF ${template.holes.size}") }
                    var previewView by remember { mutableStateOf<PreviewView?>(null) }

                    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                        status = if (it) "Camera ready" else "Camera permission is required"
                    }

                    LaunchedEffect(Unit) {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }

                    @Composable
                    private fun EditorScreen(
                        template: PhotoTemplate,
                        photos: MutableMap<Int, Uri>,
                        onBack: () -> Unit,
                        onSaveTemplate: (List<PhotoHole>) -> Unit,
                        onExport: () -> Unit,
                        onReplace: (Int) -> Unit
                    ) {
                        val holes = remember(template) { mutableStateListOf<PhotoHole>().also { it.addAll(template.holes) } }
                        var selectedIndex by remember(template) { mutableStateOf(0) }
                        var shape by remember { mutableStateOf(HoleShape.Rectangle) }
                        var status by remember { mutableStateOf("") }

                        Column(modifier = Modifier.fillMaxSize().background(Velvet).verticalScroll(rememberScrollState())) {
                            SnapFrameTopBar("FINAL COMPOSITION", onBack)
                            TemplatePreview(
                                template = template.copy(holes = holes),
                                photos = photos,
                                modifier = Modifier.fillMaxWidth().height(420.dp).padding(16.dp)
                            )
                            Text(
                                text = "PHOTO SLOTS",
                                color = Gold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                holes.forEachIndexed { index, _ ->
                                    FilterChip(
                                        selected = selectedIndex == index,
                                        onClick = { selectedIndex = index },
                                        label = { Text("${index + 1}", color = if (selectedIndex == index) Velvet else Cream) }
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onReplace(selectedIndex) }, modifier = Modifier.weight(1f)) { Text("REPLACE") }
                                Button(onClick = { onSaveTemplate(holes.toList()); status = "Template saved" }, modifier = Modifier.weight(1f)) { Text("SAVE") }
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    holes.add(PhotoHole(.10f,.10f,.90f,.30f, shape))
                                    selectedIndex = holes.lastIndex
                                    status = "Photo space added"
                                }, modifier = Modifier.weight(1f)) { Text("ADD SPACE") }
                                OutlinedButton(onClick = {
                                    if (holes.isNotEmpty()) {
                                        val index = selectedIndex.coerceIn(0, holes.lastIndex)
                                        holes.removeAt(index)
                                        selectedIndex = 0.coerceAtMost(holes.lastIndex)
                                        status = "Photo space deleted"
                                    }
                                }, modifier = Modifier.weight(1f)) { Text("DELETE") }
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                HoleShape.values().forEach { holeShape ->
                                    FilterChip(
                                        selected = shape == holeShape,
                                        onClick = {
                                            shape = holeShape
                                            if (selectedIndex in holes.indices) {
                                                holes[selectedIndex] = holes[selectedIndex].copy(shape = holeShape)
                                            }
                                        },
                                        label = { Text(holeShape.name) }
                                    )
                                }
                            }
                            if (status.isNotEmpty()) Text(status, color = Gold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                            GoldButton("SAVE & SHARE") {
                                onExport()
                                status = "Saved to Pictures/SnapFrame"
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }

                    @Composable
                    private fun SettingsScreen(countdown: Int, onCountdownChange: (Int) -> Unit, onBack: () -> Unit) {
                        Column(modifier = Modifier.fillMaxSize().background(Velvet)) {
                            SnapFrameTopBar("SETTINGS", onBack)
                            Column(modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState())) {
                                Text("DEFAULT COUNTDOWN", color = Gold, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0,3,5,10).forEach { value ->
                                        FilterChip(
                                            selected = countdown == value,
                                            onClick = { onCountdownChange(value) },
                                            label = { Text(if (value == 0) "Off" else "${value}s") }
                                        )
                                    }
                                }
                                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = DarkBurgundy) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("SAVE LOCATION", color = Gold, fontWeight = FontWeight.Bold)
                                        Text("Pictures/SnapFrame", color = Cream, modifier = Modifier.padding(top = 6.dp))
                                        Text("EXPORT FORMAT", color = Gold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                                        Text("High-quality JPEG", color = Cream, modifier = Modifier.padding(top = 6.dp))
                                        Text("SNAPFRAME 1.0", color = Gold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                                        Text("Offline photo booth editor", color = Cream, modifier = Modifier.padding(top = 6.dp))
                                    }
                                }
                            }
                        }
                    }

                    private fun saveImportedTemplate(context: Context, uri: Uri): Uri {
                        val folder = File(context.filesDir, "imports").apply { mkdirs() }
                        val file = File(folder, "frame-${System.currentTimeMillis()}.png")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(file).use { output -> input.copyTo(output) }
                        }
                        return Uri.fromFile(file)
                    }

                    private fun detectPhotoHoles(context: Context, uri: Uri): List<PhotoHole> {
                        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        if (bitmap == null) return fourPhotoGrid()
                        val w = 120
                        val h = 180
                        val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
                        val transparent = mutableListOf<Pair<Int, Int>>()
                        for (y in 0 until h) for (x in 0 until w) {
                            val pixel = small.getPixel(x, y)
                            val alpha = (pixel ushr 24) and 0xff
                            val red = (pixel shr 16) and 0xff
                            val green = (pixel shr 8) and 0xff
                            val blue = pixel and 0xff
                            if (alpha < 20 || (red > 235 && green > 235 && blue > 235)) transparent.add(x to y)
                        }
                        small.recycle()
                        if (transparent.isEmpty()) return fourPhotoGrid()

                        val xs = transparent.map { it.first }
                        val ys = transparent.map { it.second }
                        val minX = xs.minOrNull() ?: 0
                        val maxX = xs.maxOrNull() ?: w
                        val minY = ys.minOrNull() ?: 0
                        val maxY = ys.maxOrNull() ?: h
                        val bw = maxX - minX
                        val bh = maxY - minY
                        return if (bw.toFloat() / w > .45f && bh.toFloat() / h > .45f)
                            fourPhotoGrid()
                        else listOf(
                            PhotoHole(minX.toFloat()/w, minY.toFloat()/h, (maxX+1).toFloat()/w, (maxY+1).toFloat()/h)
                        )
                    }

                    private fun fourPhotoGrid() = listOf(
                        PhotoHole(.10f,.08f,.90f,.27f), PhotoHole(.10f,.30f,.90f,.49f),
                        PhotoHole(.10f,.52f,.90f,.71f), PhotoHole(.10f,.74f,.90f,.93f)
                    )

                    private fun saveTemplate(context: Context, template: PhotoTemplate) {
                        val folder = File(context.filesDir, "templates").apply { mkdirs() }
                        val data = JSONObject().apply {
                            put("id", template.id)
                            put("name", template.name)
                            put("description", template.description)
                            put("customUri", template.customUri?.toString())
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
                        File(folder, "${template.id}.json").writeText(data.toString())
                    }

                    private fun loadCustomTemplates(context: Context): List<PhotoTemplate> {
                        val folder = File(context.filesDir, "templates")
                        if (!folder.exists()) return emptyList()
                        return folder.listFiles { file -> file.extension == "json" }.orEmpty().mapNotNull { file ->
                            try {
                                val data = JSONObject(file.readText())
                                val holes = mutableListOf<PhotoHole>()
                                val array = data.getJSONArray("holes")
                                for (i in 0 until array.length()) {
                                    val hole = array.getJSONObject(i)
                                    holes.add(
                                        PhotoHole(
                                            hole.getDouble("left").toFloat(),
                                            hole.getDouble("top").toFloat(),
                                            hole.getDouble("right").toFloat(),
                                            hole.getDouble("bottom").toFloat(),
                                            try { HoleShape.valueOf(hole.optString("shape","Rectangle")) } catch (_: Exception) { HoleShape.Rectangle }
                                        )
                                    )
                                }
                                val uriText = data.optString("customUri", "")
                                PhotoTemplate(
                                    data.optString("id", file.nameWithoutExtension),
                                    data.optString("name", "Saved Template"),
                                    data.optString("description", "Saved custom template"),
                                    holes,
                                    if (uriText.isNotEmpty()) Uri.parse(uriText) else null
                                )
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }

                    private fun exportComposition(context: Context, template: PhotoTemplate, photos: Map<Int, Uri>) {
                        val width = 1200
                        val height = if (template.holes.size <= 2) 1800 else 1600
                        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = AndroidCanvas(result)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        paint.color = if (template.id.contains("burgundy")) 0xFF270813.toInt() else 0xFFF7EBD5.toInt()
                        canvas.drawRect(0f,0f,width.toFloat(),height.toFloat(),paint)

                        template.customUri?.let { uri ->
                            try {
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    BitmapFactory.decodeStream(stream)?.let { custom ->
                                        canvas.drawBitmap(custom, null, android.graphics.Rect(0,0,width,height), paint)
                                    }
                                }
                            } catch (_: Exception) {}
                        }

                        template.holes.forEachIndexed { index, hole ->
                            val target = android.graphics.RectF(
                                hole.left * width, hole.top * height,
                                hole.right * width, hole.bottom * height
                            )
                            val uri = photos[index] ?: return@forEachIndexed
                            try {
                                val photo = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@forEachIndexed
                                val scale = max(target.width()/photo.width, target.height()/photo.height)
                                val srcWidth = target.width()/scale
                                val srcHeight = target.height()/scale
                                val sx = ((photo.width-srcWidth)/2f).coerceAtLeast(0f)
                                val sy = ((photo.height-srcHeight)/2f).coerceAtLeast(0f)
                                val src = android.graphics.Rect(
                                    sx.toInt(),
                                    sy.toInt(),
                                    (sx+srcWidth).toInt().coerceAtMost(photo.width),
                                    (sy+srcHeight).toInt().coerceAtMost(photo.height)
                                )
                                val save = canvas.save()
                                val path = android.graphics.Path().apply {
                                    val rect = android.graphics.RectF(target)
                                    when (hole.shape) {
                                        HoleShape.Oval -> addOval(rect, android.graphics.Path.Direction.CW)
                                        HoleShape.Rounded -> addRoundRect(rect, target.width().coerceAtMost(target.height())*.12f, target.width().coerceAtMost(target.height())*.12f, android.graphics.Path.Direction.CW)
                                        HoleShape.Heart -> addRect(rect, android.graphics.Path.Direction.CW)
                                        HoleShape.Rectangle -> addRect(rect, android.graphics.Path.Direction.CW)
                                    }
                                }
                                canvas.clipPath(path)
                                canvas.drawBitmap(photo, src, target, paint)
                                canvas.restoreToCount(save)
                                photo.recycle()
                            } catch (_: Exception) {}
                        }

                        val values = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, "SNAPFRAME_${System.currentTimeMillis()}.jpg")
                            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SnapFrame")
                        }
                        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            result.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                        }
                        result.recycle()
                    }

                    LaunchedEffect(lensFacing, previewView) {
                        val view = previewView ?: return@LaunchedEffect
                        val providerFuture = ProcessCameraProvider.getInstance(context)
                        providerFuture.addListener({
                            val provider = providerFuture.get()
                            cameraProvider = provider
                            val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                            try {
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                            } catch (_: Exception) {
                                status = "Unable to start camera"
                            }
                        }, ContextCompat.getMainExecutor(context))
                    }

                    fun takeCapture() {
                        val nextIndex = photos.size.coerceAtMost(template.holes.lastIndex.coerceAtLeast(0))
                        val file = File(context.cacheDir, "snapframe-${System.currentTimeMillis()}.jpg")
                        val output = ImageCapture.OutputFileOptions.Builder(file).build()
                        imageCapture.takePicture(
                            output,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    photos[nextIndex] = Uri.fromFile(file)
                                    status = if (nextIndex + 1 >= template.holes.size) "PHOTO BOOTH COMPLETE" else "PHOTO ${nextIndex + 2} OF ${template.holes.size}"
                                }
                                override fun onError(exception: ImageCaptureException) {
                                    status = "Capture failed: ${exception.message}"
                                }
                            }
                        )
                    }

                    LaunchedEffect(countdownRemaining) {
                        val remaining = countdownRemaining
                        if (remaining != null) {
                            if (remaining > 0) {
                                status = remaining.toString()
                                kotlinx.coroutines.delay(1000)
                                countdownRemaining = remaining - 1
                            } else {
                                countdownRemaining = null
                                takeCapture()
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize().background(Velvet)) {
                        SnapFrameTopBar(status, onBack)
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(20.dp))) {
                            AndroidView(
                                factory = { ctx ->
                                    PreviewView(ctx).also { view ->
                                        previewView = view
                                        view.scaleType = PreviewView.ScaleType.FILL_CENTER
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            countdownRemaining?.let { remaining ->
                                if (remaining > 0) {
                                    Text(
                                        remaining.toString(),
                                        modifier = Modifier.align(Alignment.Center),
                                        color = Gold,
                                        fontSize = 88.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onGalleryImport) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = "Import from gallery", tint = Cream)
                            }
                            FloatingActionButton(
                                onClick = {
                                    if (photos.size >= template.holes.size) onComplete()
                                    else if (countdown > 0) countdownRemaining = countdown else takeCapture()
                                },
                                shape = CircleShape,
                                containerColor = Gold,
                                contentColor = Velvet,
                                modifier = Modifier.size(76.dp)
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = "Take photo", modifier = Modifier.size(34.dp))
                            }
                            IconButton(onClick = {
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                            }) {
                                Icon(Icons.Filled.Cameraswitch, contentDescription = "Switch camera", tint = Cream)
                            }
                        }
                    }
                }
            }
        }
    }

    val galleryImport = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val active = galleryTargetIndex
                ?: photos.keys.maxOrNull()?.plus(1)
                ?: 0
            photos[active.coerceAtMost(selectedTemplate.holes.lastIndex.coerceAtLeast(0))] = uri
            galleryTargetIndex = null
        }
    }

    when (screen) {
        Screen.Welcome -> WelcomeScreen(
            onStart = { screen = Screen.Library },
            onLibrary = { screen = Screen.Library },
            onTemplates = { screen = Screen.Library },
            onGallery = { galleryImport.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onSettings = { screen = Screen.Settings }
        )
        Screen.Library -> LibraryScreen(
            templates = builtInTemplates() + customTemplates,
            onBack = { screen = Screen.Welcome },
            onUse = { template ->
                selectedTemplate = template
                photos.clear()
                screen = Screen.Camera
            },
            onImport = {
                importTemplate.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
        Screen.Camera -> CameraScreen(
            template = selectedTemplate,
            photos = photos,
            countdown = countdown,
            onBack = { screen = Screen.Library },
            onComplete = { screen = Screen.Editor },
            onGalleryImport = {
                galleryTargetIndex = null
                galleryImport.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
        Screen.Editor -> EditorScreen(
            template = selectedTemplate,
            photos = photos,
            onBack = { screen = Screen.Camera },
            onSaveTemplate = { editedHoles ->
                selectedTemplate = selectedTemplate.copy(holes = editedHoles)
                saveTemplate(context, selectedTemplate)
                if (selectedTemplate !in customTemplates) customTemplates.add(selectedTemplate)
            },
            onExport = { exportComposition(context, selectedTemplate, photos) },
            onReplace = { index ->
                galleryTargetIndex = index
                galleryImport.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
        Screen.Settings -> SettingsScreen(
            countdown = countdown,
            onCountdownChange = { countdown = it },
            onBack = { screen = Screen.Welcome }
        )
    }
}
