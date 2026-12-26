package com.snapframe.photoboo

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Paint as AndroidPaint
import kotlin.math.max
import kotlin.math.abs
import kotlin.math.hypot

@Composable
internal fun Header(title: String, onBack: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack,contentDescription = "Back",tint = Cream)
        }
        Text(title,Modifier.weight(1f),color = Gold,textAlign = TextAlign.Center,fontFamily = FontFamily.Serif,fontWeight = FontWeight.Bold,fontSize = 22.sp)
        if (onBack != null) Spacer(Modifier.width(48.dp))
    }
}

@Composable
internal fun WelcomeScreen(onStart: () -> Unit,onGallery: () -> Unit,onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Velvet).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.snapframe_logo),
            contentDescription = "SNAPFRAME photo booth logo",
            modifier = Modifier.size(248.dp)
        )
        Text("Your memories, beautifully framed.",color = Cream,modifier = Modifier.padding(top = 10.dp,bottom = 22.dp))
        Surface(Modifier.fillMaxWidth().height(155.dp),shape = RoundedCornerShape(22.dp),color = DarkBurgundy) {
            Column(horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.Center) {
                Text("PHOTO BOOTH",color = Gold,fontWeight = FontWeight.Bold)
                Text("10",color = Cream,fontSize = 50.sp,fontFamily = FontFamily.Serif,fontWeight = FontWeight.Bold)
                Text("beautiful frame designs",color = Cream)
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(onStart,Modifier.fillMaxWidth().height(58.dp),colors = ButtonDefaults.buttonColors(containerColor = Gold,contentColor = Velvet)) {
            Text("STEP INSIDE",fontWeight = FontWeight.Bold)
        }
        welcomeButton("START A NEW SESSION",onStart)
        welcomeButton("BROWSE TEMPLATES",onStart)
        welcomeButton("MY TEMPLATES",onStart)
        welcomeButton("GALLERY IMPORT",onGallery)
        welcomeButton("SETTINGS",onSettings)
        Text("OFFLINE · PRIVATE · INSTANT",color = Gold,fontSize = 10.sp,modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable
private fun welcomeButton(label: String,action: () -> Unit) {
    OutlinedButton(action,Modifier.fillMaxWidth().padding(top = 7.dp).height(50.dp),colors = ButtonDefaults.outlinedButtonColors(containerColor = Burgundy,contentColor = Cream)) { Text(label) }
}

@Composable
internal fun LibraryScreen(
    templates: List<PhotoTemplate>,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onUse: (PhotoTemplate) -> Unit
) {
    Column(Modifier.fillMaxSize().background(Velvet)) {
        Header("TEMPLATE LIBRARY",onBack)
        Button(onImport,Modifier.fillMaxWidth().padding(horizontal = 12.dp),colors = ButtonDefaults.buttonColors(containerColor = Gold,contentColor = Velvet)) { Text("IMPORT YOUR FRAME") }
        LazyVerticalGrid(GridCells.Fixed(2),Modifier.fillMaxSize(),contentPadding = PaddingValues(12.dp),horizontalArrangement = Arrangement.spacedBy(10.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(templates) { template ->
                Surface(Modifier.fillMaxWidth().aspectRatio(.72f).clickable { onUse(template) },shape = RoundedCornerShape(16.dp),color = DarkBurgundy) {
                    Column(Modifier.padding(10.dp),horizontalAlignment = Alignment.CenterHorizontally) {
                        TemplateArtwork(template,Modifier.weight(1f).fillMaxWidth())
                        Text(template.name,color = Cream,fontSize = 12.sp,fontWeight = FontWeight.Bold,textAlign = TextAlign.Center)
                        Text("${template.holes.size} photo spaces · portrait",color = Gold,fontSize = 9.sp)
                        Text("USE TEMPLATE",color = Cream,fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TemplateArtwork(
    template: PhotoTemplate,
    modifier: Modifier = Modifier,
    photos: Map<Int,Uri> = emptyMap(),
    selectedHole: Int = -1,
    onHoleSelected: ((Int) -> Unit)? = null,
    onHolesChanged: ((Int,PhotoHole) -> Unit)? = null,
    photoPlacements: Map<Int,PhotoPlacement> = emptyMap(),
    photoEditSlot: Int? = null,
    onPhotoPlacementChanged: ((Int,PhotoPlacement) -> Unit)? = null,
    filmLook: FilmLook = FilmLook.Natural,
    frameLook: FrameLook = FrameLook.Cream,
    stickers: List<CompositionSticker> = emptyList(),
    selectedStickerId: Int? = null,
    onStickerMoved: ((Int,Float,Float) -> Unit)? = null,
    onStickerSelected: ((Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val bitmap = remember(template.artwork) {
        template.artwork?.let { uri -> runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull() }
    }
    val photoBitmaps = remember(photos.toMap()) {
        photos.mapNotNull { (index,uri) ->
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,bounds) }
                var sample = 1
                while (bounds.outWidth/sample > 600 || bounds.outHeight/sample > 600) sample *= 2
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize = sample })
                }
            }.getOrNull()?.let { index to it }
        }.toMap()
    }
    val density = LocalDensity.current
    val selectionCallback by rememberUpdatedState(onHoleSelected)
    val editCallback by rememberUpdatedState(onHolesChanged)
    val placementCallback by rememberUpdatedState(onPhotoPlacementChanged)
    val placementsState by rememberUpdatedState(photoPlacements)
    val stickerMoveCallback by rememberUpdatedState(onStickerMoved)
    val stickersState by rememberUpdatedState(stickers)
    val stickerSelectCallback by rememberUpdatedState(onStickerSelected)
    val pointerModifier = if (onHolesChanged == null && onPhotoPlacementChanged == null && onStickerMoved == null) Modifier else Modifier.pointerInput(template.id,template.holes.size,photoEditSlot,onHolesChanged != null,onStickerMoved != null) {
        val canvasWidth = size.width.toFloat().coerceAtLeast(1f)
        val canvasHeight = size.height.toFloat().coerceAtLeast(1f)
        if (photoEditSlot != null && placementCallback != null) {
            val slot = photoEditSlot
            detectTransformGestures { _,pan,zoomChange,_ ->
                if (slot in template.holes.indices) {
                    val previous = placementsState[slot] ?: PhotoPlacement()
                    selectionCallback?.invoke(slot)
                    placementCallback?.invoke(
                        slot,
                        previous.copy(
                            zoom = (previous.zoom*zoomChange).coerceIn(1f,4f),
                            offsetX = (previous.offsetX-pan.x/canvasWidth*2f).coerceIn(-1f,1f),
                            offsetY = (previous.offsetY-pan.y/canvasHeight*2f).coerceIn(-1f,1f)
                        )
                    )
                }
            }
        } else {
            val handleRadius = with(density) { 26.dp.toPx() }
            val stickerHitRadius = with(density) { 42.dp.toPx() }
            var movingIndex = -1
            var resizing = false
            var movingStickerId: Int? = null
            detectDragGestures(
                onDragStart = { point ->
                    movingStickerId = if (stickerMoveCallback != null) {
                        stickersState.minByOrNull { sticker ->
                            hypot(point.x-sticker.x*canvasWidth,point.y-sticker.y*canvasHeight)
                        }?.takeIf { hypot(point.x-it.x*canvasWidth,point.y-it.y*canvasHeight) <= stickerHitRadius }?.id
                    } else null
                    if (movingStickerId != null) {
                        stickerSelectCallback?.invoke(movingStickerId!!)
                    } else {
                        movingIndex = template.holes.indexOfLast { hole ->
                            point.x >= hole.left*canvasWidth && point.x <= hole.right*canvasWidth &&
                                point.y >= hole.top*canvasHeight && point.y <= hole.bottom*canvasHeight
                        }
                        resizing = movingIndex >= 0 && run {
                            val hole = template.holes[movingIndex]
                            abs(point.x-hole.right*canvasWidth) <= handleRadius &&
                                abs(point.y-hole.bottom*canvasHeight) <= handleRadius
                        }
                        if (movingIndex >= 0) selectionCallback?.invoke(movingIndex)
                    }
                },
                onDragEnd = { movingIndex = -1; movingStickerId = null },
                onDragCancel = { movingIndex = -1; movingStickerId = null }
            ) { change, drag ->
                if (movingStickerId != null) {
                    val sticker = stickersState.firstOrNull { it.id == movingStickerId }
                    if (sticker != null) {
                        stickerMoveCallback?.invoke(
                            sticker.id,
                            (sticker.x+drag.x/canvasWidth).coerceIn(0f,1f),
                            (sticker.y+drag.y/canvasHeight).coerceIn(0f,1f)
                        )
                    }
                } else if (movingIndex in template.holes.indices) {
                    val old = template.holes[movingIndex]
                    val dx = drag.x/canvasWidth
                    val dy = drag.y/canvasHeight
                    val updated = if (resizing) {
                        old.copy(
                            right = (old.right+dx).coerceIn(old.left+.025f,1f),
                            bottom = (old.bottom+dy).coerceIn(old.top+.025f,1f)
                        )
                    } else {
                        val width = old.right-old.left
                        val height = old.bottom-old.top
                        val left = (old.left+dx).coerceIn(0f,1f-width)
                        val top = (old.top+dy).coerceIn(0f,1f-height)
                        old.copy(left=left,top=top,right=left+width,bottom=top+height)
                    }
                    editCallback?.invoke(movingIndex,updated)
                }
                change.consume()
            }
        }
    }
    Canvas(modifier.then(pointerModifier)) {
        drawRect(Color(frameLook.background))
        template.holes.forEachIndexed { index,hole ->
            val pos = androidx.compose.ui.geometry.Offset(size.width*hole.left,size.height*hole.top)
            val extent = androidx.compose.ui.geometry.Size(size.width*(hole.right-hole.left),size.height*(hole.bottom-hole.top))
            val path = photoOpeningPath(hole,size.width,size.height)
            clipPath(path) {
                val photo = photoBitmaps[index]
                if (photo == null) {
                    drawRect(Color(0xAA271522),pos,extent)
                } else {
                    val source = photoSourceWindow(
                        photo.width,photo.height,extent.width/extent.height,photoPlacements[index] ?: PhotoPlacement()
                    )
                    val colorFilter = filmColorMatrix(filmLook)?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
                    drawImage(
                        photo.asImageBitmap(),
                        srcOffset = androidx.compose.ui.unit.IntOffset(source.left.toInt(),source.top.toInt()),
                        srcSize = androidx.compose.ui.unit.IntSize(
                            (source.right-source.left).toInt().coerceAtLeast(1),
                            (source.bottom-source.top).toInt().coerceAtLeast(1)
                        ),
                        dstOffset = androidx.compose.ui.unit.IntOffset(pos.x.toInt(),pos.y.toInt()),
                        dstSize = androidx.compose.ui.unit.IntSize(extent.width.toInt(),extent.height.toInt()),
                        colorFilter = colorFilter
                    )
                }
            }
        }
        bitmap?.let { artwork ->
            drawContext.canvas.saveLayer(
                androidx.compose.ui.geometry.Rect(0f,0f,size.width,size.height),
                androidx.compose.ui.graphics.Paint()
            )
            try {
                drawImage(artwork.asImageBitmap(),dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(),size.height.toInt()))
                template.holes.forEach { hole ->
                    drawPath(photoOpeningPath(hole,size.width,size.height),Color.Transparent,blendMode = BlendMode.Clear)
                }
            } finally {
                drawContext.canvas.restore()
            }
        }
        val borderWidth = size.minDimension*.008f
        drawRect(
            Color(frameLook.border),
           topLeft = androidx.compose.ui.geometry.Offset(borderWidth/2,borderWidth/2),
           size = androidx.compose.ui.geometry.Size(size.width-borderWidth,size.height-borderWidth),
           style = Stroke(borderWidth)
        )
        val stickerPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = AndroidPaint.Align.CENTER
            textSize = size.width*.045f
            setShadowLayer(size.width*.004f,0f,0f,android.graphics.Color.BLACK)
        }
        stickers.forEach { sticker ->
            val center = androidx.compose.ui.geometry.Offset(sticker.x*size.width,sticker.y*size.height)
            if (sticker.id == selectedStickerId) drawCircle(Cream,24.dp.toPx(),center,style = Stroke(2.dp.toPx()))
            drawContext.canvas.nativeCanvas.drawText(
                sticker.glyph,center.x,center.y+stickerPaint.textSize*.35f,stickerPaint
            )
        }
        template.holes.forEachIndexed { index,hole ->
            val pos = androidx.compose.ui.geometry.Offset(size.width*hole.left,size.height*hole.top)
            val extent = androidx.compose.ui.geometry.Size(size.width*(hole.right-hole.left),size.height*(hole.bottom-hole.top))
            drawPath(
                photoOpeningPath(hole,size.width,size.height),
                if (index == selectedHole) Cream else Gold,
                style = Stroke(if (index == selectedHole) 3.dp.toPx() else 2.dp.toPx())
            )
            if (index == selectedHole) {
                drawCircle(Gold,9.dp.toPx(),pos+androidx.compose.ui.geometry.Offset(extent.width,extent.height))
            }
        }
    }
}

private fun photoOpeningPath(hole: PhotoHole,width: Float,height: Float) =
    Path().apply {
        val left = width*hole.left
        val top = height*hole.top
        val right = width*hole.right
        val bottom = height*hole.bottom
        val rect = androidx.compose.ui.geometry.Rect(left,top,right,bottom)
        when (hole.shape) {
            HoleShape.Oval -> addOval(rect)
            HoleShape.Rounded -> addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    rect,
                    androidx.compose.ui.geometry.CornerRadius(minOf(right-left,bottom-top)*.12f)
                )
            )
            HoleShape.Heart -> {
                moveTo(rect.center.x,rect.bottom)
                cubicTo(rect.left,rect.top+(bottom-top)*.5f,rect.left,rect.top,rect.center.x,rect.top+(bottom-top)*.28f)
                cubicTo(rect.right,rect.top,rect.right,rect.top+(bottom-top)*.5f,rect.center.x,rect.bottom)
                close()
            }
            HoleShape.Rectangle -> addRect(rect)
        }
    }

@Composable
internal fun EditorScreen(
    template: PhotoTemplate,
    photos: Map<Int,android.net.Uri>,
    activePhotoSlot: Int,
    onActivePhotoSlotChanged: (Int) -> Unit,
    photoPlacements: Map<Int,PhotoPlacement>,
    frameLook: FrameLook,
    filmLook: FilmLook,
    stickers: List<CompositionSticker>,
    selectedStickerId: Int?,
    onBack: () -> Unit,
    onRetake: (Int) -> Unit,
    onReplace: (Int) -> Unit,
    onSave: (List<PhotoHole>) -> Unit,
    onExport: (List<PhotoHole>) -> Unit,
    onPhotoPlacementChanged: (Int,PhotoPlacement) -> Unit,
    onFrameLookChanged: (FrameLook) -> Unit,
    onFilmLookChanged: (FilmLook) -> Unit,
    onAddSticker: (String) -> Unit,
    onStickerMoved: (Int,Float,Float) -> Unit,
    onStickerSelected: (Int) -> Unit,
    onStickerRemoved: (Int) -> Unit
) {
    val holes = remember(template.id) { mutableStateListOf<PhotoHole>().also { it.addAll(template.holes) } }
    var active by remember(template.id) { mutableIntStateOf(activePhotoSlot.coerceAtLeast(0)) }
    var shape by remember { mutableStateOf(HoleShape.Rectangle) }
    var message by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf("PHOTOS") }
    fun selectPhotoSlot(index: Int) {
        active = index.coerceIn(0,holes.lastIndex.coerceAtLeast(0))
        onActivePhotoSlotChanged(active)
    }
    Column(Modifier.fillMaxSize().background(Velvet).verticalScroll(rememberScrollState())) {
        Header("FINISH YOUR STRIP",onBack)
        TemplateArtwork(
            template.copy(holes = holes),
            Modifier.fillMaxWidth().aspectRatio(2f/3f).padding(16.dp),
            photos,
            selectedHole = active,
            onHoleSelected = { selectPhotoSlot(it) },
            onHolesChanged = if (activeTab == "OPENINGS") { index,hole ->
                    if (index in holes.indices) {
                        holes[index] = hole
                        active = index
                        message = "Opening adjusted"
                    }
                } else null,
            photoPlacements = photoPlacements,
            photoEditSlot = active.takeIf { activeTab == "PHOTOS" },
            onPhotoPlacementChanged = onPhotoPlacementChanged.takeIf { activeTab == "PHOTOS" },
            filmLook = filmLook,
            frameLook = frameLook,
            stickers = stickers,
            selectedStickerId = selectedStickerId,
            onStickerMoved = onStickerMoved.takeIf { activeTab == "STICKERS" },
            onStickerSelected = onStickerSelected.takeIf { activeTab == "STICKERS" }
        )
        Text("Photos sit behind the frame. Edit each photo and decorate your strip.",color = Cream,fontSize = 11.sp,modifier = Modifier.fillMaxWidth(),textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("PHOTOS","OPENINGS","FRAMES","FILM","STICKERS").forEach { tab ->
                FilterChip(activeTab == tab,{ activeTab = tab },label = { Text(tab) })
            }
        }

        when (activeTab) {
            "PHOTOS" -> {
                Text("PHOTO SLOTS",color = Gold,fontWeight = FontWeight.Bold,modifier = Modifier.padding(horizontal = 16.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    holes.indices.forEach { index -> FilterChip(active == index,{ selectPhotoSlot(index) },label = { Text("PHOTO ${index+1}") }) }
                }
                val placement = photoPlacements[active] ?: PhotoPlacement()
                Text("ZOOM ${"%.1f".format(placement.zoom)}× · Pinch to zoom or drag to reposition.",color = Cream,fontSize = 12.sp,modifier = Modifier.padding(horizontal = 16.dp))
                Slider(
                    value = placement.zoom,
                    onValueChange = { onPhotoPlacementChanged(active,placement.copy(zoom = it)) },
                    valueRange = 1f..4f,
                    steps = 29,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ onRetake(active) },Modifier.weight(1f)) { Text("RETAKE") }
                    OutlinedButton({ onReplace(active) },Modifier.weight(1f)) { Text("REPLACE PHOTO") }
                }
                OutlinedButton({ onPhotoPlacementChanged(active,PhotoPlacement()) },Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { Text("RESET CROP") }
            }

            "OPENINGS" -> {
                Text("Drag openings to move them; use the gold corner to resize.",color = Cream,fontSize = 11.sp,modifier = Modifier.fillMaxWidth(),textAlign = TextAlign.Center)
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({
                        holes.add(PhotoHole(.1f,.1f,.9f,.3f,shape))
                        selectPhotoSlot(holes.lastIndex)
                        message = "Space added"
                    },Modifier.weight(1f)) { Text("ADD OPENING") }
                    OutlinedButton({
                        if (active in holes.indices) {
                            holes.removeAt(active)
                            selectPhotoSlot(active.coerceAtMost(holes.lastIndex.coerceAtLeast(0)))
                            message = "Opening removed"
                        }
                    },Modifier.weight(1f)) { Text("DELETE OPENING") }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HoleShape.entries.forEach { item ->
                        FilterChip(shape == item,{
                            shape = item
                            if (active in holes.indices) holes[active] = holes[active].copy(shape = item)
                        },label = { Text(item.name) })
                    }
                }
                Button({ onSave(holes.toList()); message = "Template saved" },Modifier.fillMaxWidth().padding(horizontal = 12.dp),colors = ButtonDefaults.buttonColors(containerColor = DarkBurgundy,contentColor = Gold)) {
                    Text("SAVE TEMPLATE")
                }
            }

            "FRAMES" -> {
                Text("FRAME COLOR",color = Gold,fontWeight = FontWeight.Bold,modifier = Modifier.padding(horizontal = 16.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FrameLook.entries.forEach { look ->
                        FilterChip(frameLook == look,{ onFrameLookChanged(look) },label = { Text(look.label) })
                    }
                }
            }

            "FILM" -> {
                Text("FILM LOOK",color = Gold,fontWeight = FontWeight.Bold,modifier = Modifier.padding(horizontal = 16.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilmLook.entries.forEach { look ->
                        FilterChip(filmLook == look,{ onFilmLookChanged(look) },label = { Text(look.label) })
                    }
                }
            }

            "STICKERS" -> {
                Text("TAP TO ADD A STICKER, THEN DRAG IT ON THE PREVIEW.",color = Gold,fontSize = 11.sp,modifier = Modifier.fillMaxWidth(),textAlign = TextAlign.Center)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("❤️","✨","🎉","⭐","🌸","📸").forEach { glyph ->
                        OutlinedButton({ onAddSticker(glyph) }) { Text(glyph,fontSize = 20.sp) }
                    }
                }
                OutlinedButton(
                    { selectedStickerId?.let(onStickerRemoved) },
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    enabled = selectedStickerId != null
                ) { Text("REMOVE SELECTED STICKER") }
            }
        }
        if (message.isNotEmpty()) Text(message,Modifier.fillMaxWidth(),color = Gold,textAlign = TextAlign.Center)
        Button({ onExport(holes.toList()) },Modifier.fillMaxWidth().padding(12.dp),colors = ButtonDefaults.buttonColors(containerColor = Gold,contentColor = Velvet)) { Text("SAVE FINISHED PHOTO") }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun SettingsScreen(countdown: Int,onChange: (Int) -> Unit,onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Velvet)) {
        Header("SETTINGS",onBack)
        Column(Modifier.padding(18.dp)) {
            Text("DEFAULT COUNTDOWN",color = Gold,fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0,3,5,10).forEach { seconds ->
                    FilterChip(countdown == seconds,{ onChange(seconds) },label = { Text(if (seconds == 0) "OFF" else "${seconds}s") })
                }
            }
            Surface(Modifier.fillMaxWidth(),shape = RoundedCornerShape(16.dp),color = DarkBurgundy) {
                Column(Modifier.padding(16.dp)) {
                    Text("SAVE LOCATION",color = Gold,fontWeight = FontWeight.Bold)
                    Text("Pictures/SnapFrame",color = Cream)
                    Text("JPEG · High quality",color = Cream,modifier = Modifier.padding(top = 14.dp))
                    Text("SNAPFRAME 1.0.5 · Offline photo booth",color = Gold,modifier = Modifier.padding(top = 20.dp))
                }
            }
        }
    }
}
