package com.snapframe.photoboo

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

internal fun importArtwork(context: Context, source: Uri): Uri {
    val image = File(context.filesDir,"frame-${System.currentTimeMillis()}.image")
    context.contentResolver.openInputStream(source)?.use { input ->
        FileOutputStream(image).use { output -> input.copyTo(output) }
    } ?: throw IllegalArgumentException("Couldn't read selected image")
    return Uri.fromFile(image)
}

private fun decodeImage(context: Context, uri: Uri, bound: Int = 2400): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth/sample > bound || bounds.outHeight/sample > bound) sample *= 2
    return context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

internal fun detectOpenings(context: Context, uri: Uri): List<PhotoHole> {
    val bitmap = decodeImage(context,uri,900) ?: return fallbackOpenings()
    val width = 100
    val height = (bitmap.height*(width.toFloat()/bitmap.width)).toInt().coerceIn(1,400)
    val small = Bitmap.createScaledBitmap(bitmap,width,height,true)
    val emptyPixels = ArrayList<Pair<Int,Int>>()
    for (y in 0 until height) for (x in 0 until width) {
        if ((small.getPixel(x,y) ushr 24) < 24) emptyPixels.add(x to y)
    }
    small.recycle()
    bitmap.recycle()
    if (emptyPixels.size < width*height/50) return fallbackOpenings()
    val left = emptyPixels.minOf { it.first }
    val right = emptyPixels.maxOf { it.first } + 1
    val top = emptyPixels.minOf { it.second }
    val bottom = emptyPixels.maxOf { it.second } + 1
    if ((right-left).toFloat()/width > .85f && (bottom-top).toFloat()/height > .85f) return fallbackOpenings()
    return listOf(PhotoHole(left.toFloat()/width,top.toFloat()/height,right.toFloat()/width,bottom.toFloat()/height))
}

private fun fallbackOpenings() = listOf(
    PhotoHole(.10f,.08f,.90f,.27f),PhotoHole(.10f,.30f,.90f,.49f),
    PhotoHole(.10f,.52f,.90f,.71f),PhotoHole(.10f,.74f,.90f,.93f)
)

internal fun saveTemplate(context: Context, template: PhotoTemplate) {
    val directory = File(context.filesDir,"templates").apply { mkdirs() }
    val value = JSONObject().apply {
        put("id",template.id)
        put("name",template.name)
        put("artwork",template.artwork?.toString() ?: "")
        put("holes",JSONArray().apply {
            template.holes.forEach { hole ->
                put(JSONObject().apply {
                    put("left",hole.left.toDouble())
                    put("top",hole.top.toDouble())
                    put("right",hole.right.toDouble())
                    put("bottom",hole.bottom.toDouble())
                    put("shape",hole.shape.name)
                })
            }
        })
    }
    File(directory,"${template.id}.json").writeText(value.toString())
}

internal fun loadSavedTemplates(context: Context): List<PhotoTemplate> {
    val directory = File(context.filesDir,"templates")
    return directory.listFiles { file -> file.extension == "json" }.orEmpty().mapNotNull { file ->
        try {
            val value = JSONObject(file.readText())
            val holesJson = value.getJSONArray("holes")
            val holes = (0 until holesJson.length()).map { index ->
                val hole = holesJson.getJSONObject(index)
                PhotoHole(
                    hole.getDouble("left").toFloat(),
                    hole.getDouble("top").toFloat(),
                    hole.getDouble("right").toFloat(),
                    hole.getDouble("bottom").toFloat(),
                    runCatching { HoleShape.valueOf(hole.optString("shape")) }.getOrDefault(HoleShape.Rectangle)
                )
            }
            val artwork = value.optString("artwork","")
            PhotoTemplate(value.getString("id"),value.getString("name"),holes,artwork.takeIf { it.isNotBlank() }?.let(Uri::parse))
        } catch (_: Exception) { null }
    }
}

internal fun exportComposition(
    context: Context,
    template: PhotoTemplate,
    photos: Map<Int,Uri>,
    photoPlacements: Map<Int,PhotoPlacement>,
    frameLook: FrameLook,
    filmLook: FilmLook,
    stickers: List<CompositionSticker>
) {
    val width = 1200
    val height = 1800
    val result = Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawColor(frameLook.background.toInt())

    template.holes.forEachIndexed { index,hole ->
        val uri = photos[index] ?: return@forEachIndexed
        val photo = decodeImage(context,uri,4000) ?: return@forEachIndexed
        val target = android.graphics.RectF(hole.left*width,hole.top*height,hole.right*width,hole.bottom*height)
        val crop = photoSourceWindow(
            photo.width,photo.height,target.width()/target.height(),photoPlacements[index] ?: PhotoPlacement()
        )
        val source = android.graphics.Rect(
            crop.left.toInt().coerceIn(0,photo.width-1),
            crop.top.toInt().coerceIn(0,photo.height-1),
            crop.right.toInt().coerceIn(1,photo.width),
            crop.bottom.toInt().coerceIn(1,photo.height)
        )
        val path = photoOpeningPath(hole,width.toFloat(),height.toFloat())
        val save = canvas.save()
        canvas.clipPath(path)
        val photoPaint = Paint(paint).apply {
            colorFilter = filmColorMatrix(filmLook)?.let { ColorMatrixColorFilter(ColorMatrix(it)) }
        }
        canvas.drawBitmap(photo,source,target,photoPaint)
        canvas.restoreToCount(save)
        photo.recycle()
    }

    template.artwork?.let { uri ->
        decodeImage(context,uri,max(width,height))?.let { artwork ->
            val layer = canvas.saveLayer(0f,0f,width.toFloat(),height.toFloat(),null)
            canvas.drawBitmap(artwork,null,android.graphics.Rect(0,0,width,height),paint)
            val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            }
            template.holes.forEach { hole ->
                canvas.drawPath(photoOpeningPath(hole,width.toFloat(),height.toFloat()),clearPaint)
            }
            canvas.restoreToCount(layer)
            artwork.recycle()
        }
    }

    val borderWidth = width*.008f
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = frameLook.border.toInt()
        style = Paint.Style.STROKE
        strokeWidth = borderWidth
    }
    canvas.drawRect(
        borderWidth/2,borderWidth/2,width-borderWidth/2,height-borderWidth/2,borderPaint
    )
    val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = width*.045f
        setShadowLayer(width*.004f,0f,0f,android.graphics.Color.BLACK)
    }
    stickers.forEach { sticker ->
        canvas.drawText(sticker.glyph,sticker.x*width,sticker.y*height+stickerPaint.textSize*.35f,stickerPaint)
    }

    val details = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME,"SNAPFRAME_${System.currentTimeMillis()}.jpg")
        put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/SnapFrame")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,details)
        ?: throw IllegalStateException("Couldn't create image in gallery")
    try {
        val output = context.contentResolver.openOutputStream(uri) ?: error("Couldn't open image output")
        output.use { if (!result.compress(Bitmap.CompressFormat.JPEG,95,it)) error("Couldn't encode JPEG") }
    } catch (e: Exception) {
        context.contentResolver.delete(uri,null,null)
        throw e
    } finally {
        result.recycle()
    }
}

private fun photoOpeningPath(hole: PhotoHole,width: Float,height: Float) =
    Path().apply {
        val target = RectF(hole.left*width,hole.top*height,hole.right*width,hole.bottom*height)
        when (hole.shape) {
            HoleShape.Oval -> addOval(target,Path.Direction.CW)
            HoleShape.Rounded -> {
                val radius = target.width().coerceAtMost(target.height())*.12f
                addRoundRect(target,radius,radius,Path.Direction.CW)
            }
            HoleShape.Heart -> {
                moveTo(target.centerX(),target.bottom)
                cubicTo(target.left,target.top+target.height()*.5f,target.left,target.top,target.centerX(),target.top+target.height()*.28f)
                cubicTo(target.right,target.top,target.right,target.top+target.height()*.5f,target.centerX(),target.bottom)
                close()
            }
            HoleShape.Rectangle -> addRect(target,Path.Direction.CW)
        }
    }
