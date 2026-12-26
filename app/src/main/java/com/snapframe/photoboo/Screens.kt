package com.snapframe.photoboo

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.abs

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
    onHolesChanged: ((Int,PhotoHole) -> Unit)? = null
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
    val pointerModifier = if (onHolesChanged == null) Modifier else Modifier.pointerInput(template.id,template.holes.size) {
        val canvasWidth = size.width.toFloat().coerceAtLeast(1f)
        val canvasHeight = size.height.toFloat().coerceAtLeast(1f)
        val handleRadius = with(density) { 26.dp.toPx() }
        var movingIndex = -1
        var resizing = false
        detectDragGestures(
            onDragStart = { point ->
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
            },
            onDragEnd = { movingIndex = -1 },
            onDragCancel = { movingIndex = -1 }
        ) { change, drag ->
            if (movingIndex in template.holes.indices) {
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
    Canvas(modifier.then(pointerModifier)) {
        drawRect(if (template.id == "minimal") Color.White else DarkBurgundy)
        template.holes.forEachIndexed { index,hole ->
            val pos = androidx.compose.ui.geometry.Offset(size.width*hole.left,size.height*hole.top)
            val extent = androidx.compose.ui.geometry.Size(size.width*(hole.right-hole.left),size.height*(hole.bottom-hole.top))
            val path = photoOpeningPath(hole,size.width,size.height)
            clipPath(path) {
                val photo = photoBitmaps[index]
                if (photo == null) {
                    drawRect(Color(0xAA271522),pos,extent)
                } else {
                    val targetAspect = extent.width/extent.height
                    val sourceWidth = if (photo.width.toFloat()/photo.height > targetAspect) (photo.height*targetAspect).toInt() else photo.width
                    val sourceHeight = if (photo.width.toFloat()/photo.height > targetAspect) photo.height else (photo.width/targetAspect).toInt()
                    drawImage(
                        photo.asImageBitmap(),
                        srcOffset = androidx.compose.ui.unit.IntOffset((photo.width-sourceWidth)/2,(photo.height-sourceHeight)/2),
                        srcSize = androidx.compose.ui.unit.IntSize(sourceWidth,sourceHeight),
                        dstOffset = androidx.compose.ui.unit.IntOffset(pos.x.toInt(),pos.y.toInt()),
                        dstSize = androidx.compose.ui.unit.IntSize(extent.width.toInt(),extent.height.toInt())
                    )
                }
            }
        }
        bitmap?.let { artwork ->
            val layer = drawContext.canvas.saveLayer(
                androidx.compose.ui.geometry.Rect(0f,0f,size.width,size.height),
                androidx.compose.ui.graphics.Paint()
            )
            try {
                drawImage(artwork.asImageBitmap(),dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(),size.height.toInt()))
                template.holes.forEach { hole ->
                    drawPath(photoOpeningPath(hole,size.width,size.height),Color.Transparent,blendMode = BlendMode.Clear)
                }
            } finally {
                drawContext.canvas.restoreToCount(layer)
            }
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
    onBack: () -> Unit,
    onReplace: (Int) -> Unit,
    onSave: (List<PhotoHole>) -> Unit,
    onExport: (List<PhotoHole>) -> Unit
) {
    val holes = remember(template.id) { mutableStateListOf<PhotoHole>().also { it.addAll(template.holes) } }
    var active by remember { mutableIntStateOf(0) }
    var shape by remember { mutableStateOf(HoleShape.Rectangle) }
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Velvet).verticalScroll(rememberScrollState())) {
        Header("PHOTO REVIEW",onBack)
        TemplateArtwork(
            template.copy(holes = holes),
            Modifier.fillMaxWidth().height(390.dp).padding(16.dp),
            photos,
            selectedHole = active,
            onHoleSelected = { active = it },
            onHolesChanged = { index,hole ->
                if (index in holes.indices) {
                    holes[index] = hole
                    active = index
                    message = "Opening adjusted"
                }
            }
        )
        Text("Photos sit behind the frame. Adjust openings to edit the cutout mask.",color = Cream,fontSize = 11.sp,modifier = Modifier.fillMaxWidth(),textAlign = TextAlign.Center)
        Text("Drag an opening to move it; drag its gold corner to resize.",color = Cream,fontSize = 11.sp,modifier = Modifier.fillMaxWidth(),textAlign = TextAlign.Center)
        Text("PHOTO SLOTS",color = Gold,fontWeight = FontWeight.Bold,modifier = Modifier.padding(horizontal = 16.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            holes.forEachIndexed { index,_ -> FilterChip(active == index,{ active = index },label = { Text("PHOTO ${index+1}") }) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ onReplace(active) },Modifier.weight(1f)) { Text("REPLACE PHOTO") }
            OutlinedButton({
                holes.add(PhotoHole(.1f,.1f,.9f,.3f,shape))
                active = holes.lastIndex
                message = "Space added"
            },Modifier.weight(1f)) { Text("ADD SPACE") }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HoleShape.entries.forEach { item ->
                FilterChip(shape == item,{
                    shape = item
                    if (active in holes.indices) holes[active] = holes[active].copy(shape = item)
                },label = { Text(item.name) })
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                if (active in holes.indices) {
                    holes.removeAt(active)
                    active = active.coerceAtMost(holes.lastIndex.coerceAtLeast(0))
                    message = "Space removed"
                }
            },Modifier.weight(1f)) { Text("DELETE SPACE") }
            OutlinedButton({ onSave(holes.toList()); message = "Template saved" },Modifier.weight(1f)) { Text("SAVE TEMPLATE") }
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
                    Text("SNAPFRAME 1.0.4 · Offline photo booth",color = Gold,modifier = Modifier.padding(top = 20.dp))
                }
            }
        }
    }
}
