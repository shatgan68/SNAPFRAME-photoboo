package com.snapframe.photoboo

import android.graphics.BitmapFactory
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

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
        Text("SNAPFRAME",color = Gold,fontFamily = FontFamily.Serif,fontWeight = FontWeight.Bold,fontSize = 38.sp)
        Text("Your memories, beautifully framed.",color = Cream,modifier = Modifier.padding(top = 8.dp,bottom = 24.dp))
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
internal fun TemplateArtwork(template: PhotoTemplate,modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(template.artwork) {
        template.artwork?.let { uri -> runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull() }
    }
    Canvas(modifier) {
        drawRect(if (template.id == "minimal") Color.White else DarkBurgundy)
        bitmap?.let { drawImage(it.asImageBitmap(),dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(),size.height.toInt())) }
        template.holes.forEach { hole ->
            val pos = androidx.compose.ui.geometry.Offset(size.width*hole.left,size.height*hole.top)
            val extent = androidx.compose.ui.geometry.Size(size.width*(hole.right-hole.left),size.height*(hole.bottom-hole.top))
            drawRect(Color(0xAA271522),pos,extent)
            drawRect(Gold,pos,extent,style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
internal fun EditorScreen(
    template: PhotoTemplate,
    photos: Map<Int,android.net.Uri>,
    onBack: () -> Unit,
    onReplace: (Int) -> Unit,
    onSave: (List<PhotoHole>) -> Unit,
    onExport: () -> Unit
) {
    val holes = remember(template.id) { mutableStateListOf<PhotoHole>().also { it.addAll(template.holes) } }
    var active by remember { mutableIntStateOf(0) }
    var shape by remember { mutableStateOf(HoleShape.Rectangle) }
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Velvet).verticalScroll(rememberScrollState())) {
        Header("PHOTO REVIEW",onBack)
        TemplateArtwork(template.copy(holes = holes),Modifier.fillMaxWidth().height(390.dp).padding(16.dp))
        Text("PHOTO SLOTS",color = Gold,fontWeight = FontWeight.Bold,modifier = Modifier.padding(horizontal = 16.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            holes.forEachIndexed { index,_ -> FilterChip(active == index,{ active = index },label = { Text("PHOTO ${index+1}") }) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ onReplace(active) },Modifier.weight(1f)) { Text("REPLACE PHOTO") }
            OutlinedButton({ holes.add(PhotoHole(.1f,.1f,.9f,.3f,shape)); message = "Space added" },Modifier.weight(1f)) { Text("ADD SPACE") }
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
        Button(onExport,Modifier.fillMaxWidth().padding(12.dp),colors = ButtonDefaults.buttonColors(containerColor = Gold,contentColor = Velvet)) { Text("SAVE FINISHED PHOTO") }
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
                    Text("SNAPFRAME 1.0 · Offline photo booth",color = Gold,modifier = Modifier.padding(top = 20.dp))
                }
            }
        }
    }
}
