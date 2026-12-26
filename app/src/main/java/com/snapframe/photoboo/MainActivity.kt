package com.snapframe.photoboo

import android.Manifest
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

internal val Burgundy = Color(0xFF3B0718)
internal val DarkBurgundy = Color(0xFF270813)
internal val Velvet = Color(0xFF16040B)
internal val Gold = Color(0xFFDDB86B)
internal val Cream = Color(0xFFF7EBD5)

internal enum class HoleShape { Rectangle, Rounded, Oval, Heart }
internal enum class Screen { Welcome, Library, Camera, Editor, Settings }

internal data class PhotoHole(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val shape: HoleShape = HoleShape.Rectangle
)

internal data class PhotoTemplate(
    val id: String,
    val name: String,
    val holes: List<PhotoHole>,
    val artwork: Uri? = null
)

private fun builtIns() = listOf(
    PhotoTemplate("classic","Classic Photo Strip",listOf(PhotoHole(.12f,.07f,.88f,.27f),PhotoHole(.12f,.29f,.88f,.49f),PhotoHole(.12f,.51f,.88f,.71f),PhotoHole(.12f,.73f,.88f,.93f))),
    PhotoTemplate("double","Double Photo Strip",listOf(PhotoHole(.08f,.08f,.46f,.92f),PhotoHole(.54f,.08f,.92f,.92f))),
    PhotoTemplate("vertical","Four-Photo Vertical Strip",listOf(PhotoHole(.12f,.06f,.88f,.25f),PhotoHole(.12f,.27f,.88f,.46f),PhotoHole(.12f,.48f,.88f,.67f),PhotoHole(.12f,.69f,.88f,.88f))),
    PhotoTemplate("grid","Two-by-Two Photo Grid",listOf(PhotoHole(.07f,.07f,.48f,.48f),PhotoHole(.52f,.07f,.93f,.48f),PhotoHole(.07f,.52f,.48f,.93f),PhotoHole(.52f,.52f,.93f,.93f))),
    PhotoTemplate("portrait","Four-Photo Portrait Card",listOf(PhotoHole(.08f,.07f,.48f,.47f),PhotoHole(.52f,.07f,.92f,.47f),PhotoHole(.08f,.51f,.48f,.91f),PhotoHole(.52f,.51f,.92f,.91f))),
    PhotoTemplate("vintage","Vintage Booth",listOf(PhotoHole(.10f,.09f,.90f,.31f),PhotoHole(.10f,.36f,.90f,.58f),PhotoHole(.10f,.63f,.90f,.85f))),
    PhotoTemplate("minimal","Minimalist White Frame",listOf(PhotoHole(.10f,.09f,.90f,.31f),PhotoHole(.10f,.36f,.90f,.58f),PhotoHole(.10f,.63f,.90f,.85f))),
    PhotoTemplate("burgundy","Burgundy and Gold Frame",listOf(PhotoHole(.08f,.08f,.46f,.46f),PhotoHole(.54f,.08f,.92f,.46f),PhotoHole(.08f,.54f,.46f,.92f),PhotoHole(.54f,.54f,.92f,.92f))),
    PhotoTemplate("polaroid","Polaroid Collection",listOf(PhotoHole(.09f,.09f,.46f,.38f),PhotoHole(.54f,.09f,.91f,.38f),PhotoHole(.09f,.62f,.46f,.91f),PhotoHole(.54f,.62f,.91f,.91f))),
    PhotoTemplate("celebration","Celebration Photo Frame",listOf(PhotoHole(.07f,.08f,.46f,.47f),PhotoHole(.54f,.08f,.93f,.47f),PhotoHole(.07f,.53f,.46f,.92f),PhotoHole(.54f,.53f,.93f,.92f)))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold, secondary = Gold, background = Velvet,
                    surface = DarkBurgundy, onPrimary = Velvet,
                    onBackground = Cream, onSurface = Cream
                )
            ) { SnapFrameApp() }
        }
    }
}

@Composable
private fun SnapFrameApp() {
    val context = LocalContext.current
    var screen by remember { mutableStateOf(Screen.Welcome) }
    var template by remember { mutableStateOf(builtIns().first()) }
    val photos = remember { mutableStateMapOf<Int, Uri>() }
    val photoPlacements = remember { mutableStateMapOf<Int,PhotoPlacement>() }
    var frameLook by remember { mutableStateOf(FrameLook.Cream) }
    var filmLook by remember { mutableStateOf(FilmLook.Natural) }
    val stickers = remember { mutableStateListOf<CompositionSticker>() }
    var selectedStickerId by remember { mutableStateOf<Int?>(null) }
    var nextStickerId by remember { mutableIntStateOf(1) }
    val savedTemplates = remember { mutableStateListOf<PhotoTemplate>() }
    var countdown by remember { mutableIntStateOf(3) }
    var selectedSlot by remember { mutableStateOf<Int?>(null) }
    var retakeSlot by remember { mutableStateOf<Int?>(null) }
    var activePhotoSlot by remember { mutableIntStateOf(0) }

    fun resetComposition() {
        photos.clear()
        photoPlacements.clear()
        stickers.clear()
        frameLook = FrameLook.Cream
        filmLook = FilmLook.Natural
        selectedStickerId = null
        activePhotoSlot = 0
    }

    LaunchedEffect(Unit) { savedTemplates.addAll(loadSavedTemplates(context)) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val index = selectedSlot ?: (photos.keys.maxOrNull()?.plus(1) ?: 0)
            val slot = index.coerceIn(0,template.holes.lastIndex.coerceAtLeast(0))
            photos[slot] = uri
            photoPlacements[slot] = PhotoPlacement()
        }
        selectedSlot = null
    }
    val framePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val artwork = importArtwork(context,uri)
            template = PhotoTemplate("custom-${System.currentTimeMillis()}","Imported Frame",detectOpenings(context,artwork),artwork)
            resetComposition()
            screen = Screen.Editor
        }
    }
    val imageRequest = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    when (screen) {
        Screen.Welcome -> WelcomeScreen(
            onStart = { screen = Screen.Library },
            onGallery = { selectedSlot = null; photoPicker.launch(imageRequest) },
            onSettings = { screen = Screen.Settings }
        )
        Screen.Library -> LibraryScreen(
            templates = builtIns() + savedTemplates,
            onBack = { screen = Screen.Welcome },
            onImport = { framePicker.launch(imageRequest) },
            onUse = { template = it; resetComposition(); retakeSlot = null; screen = Screen.Camera }
        )
        Screen.Camera -> CameraScreen(
            template = template, photos = photos, countdown = countdown, retakeSlot = retakeSlot,
            onBack = {
                if (retakeSlot != null) {
                    retakeSlot = null
                    screen = Screen.Editor
                } else screen = Screen.Library
            },
            onDone = {
                retakeSlot?.let { photoPlacements[it] = PhotoPlacement() }
                retakeSlot = null
                screen = Screen.Editor
            },
            onGallery = { selectedSlot = null; photoPicker.launch(imageRequest) }
        )
        Screen.Editor -> EditorScreen(
            template = template, photos = photos,
            activePhotoSlot = activePhotoSlot,
            onActivePhotoSlotChanged = { activePhotoSlot = it },
            photoPlacements = photoPlacements,
            frameLook = frameLook,
            filmLook = filmLook,
            stickers = stickers,
            selectedStickerId = selectedStickerId,
            onBack = { screen = Screen.Camera },
            onReplace = { slot -> selectedSlot = slot; photoPicker.launch(imageRequest) },
            onRetake = { slot -> activePhotoSlot = slot; retakeSlot = slot; screen = Screen.Camera },
            onSave = { holes ->
                template = template.copy(holes = holes)
                saveTemplate(context,template)
                if (savedTemplates.none { it.id == template.id }) savedTemplates.add(template)
            },
            onExport = { holes ->
                exportComposition(
                    context,template.copy(holes = holes),photos,photoPlacements,frameLook,filmLook,stickers.toList()
                )
            },
            onPhotoPlacementChanged = { slot,placement -> photoPlacements[slot] = placement },
            onFrameLookChanged = { frameLook = it },
            onFilmLookChanged = { filmLook = it },
            onAddSticker = { glyph ->
                val stickerIndex = stickers.size
                val sticker = CompositionSticker(
                    nextStickerId++,glyph,
                    x = .34f+(stickerIndex%4)*.1f,
                    y = .36f+(stickerIndex/4%4)*.1f
                )
                stickers.add(sticker)
                selectedStickerId = sticker.id
            },
            onStickerMoved = { id,x,y ->
                val index = stickers.indexOfFirst { it.id == id }
                if (index >= 0) stickers[index] = stickers[index].copy(x = x,y = y)
            },
            onStickerSelected = { selectedStickerId = it },
            onStickerRemoved = { id ->
                stickers.removeAll { it.id == id }
                selectedStickerId = null
            }
        )
        Screen.Settings -> SettingsScreen(countdown,{ countdown = it },{ screen = Screen.Welcome })
    }
}
