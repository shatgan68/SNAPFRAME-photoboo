package com.snapframe.photoboo

internal data class PhotoPlacement(
    val zoom: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

internal data class CompositionSticker(
    val id: Int,
    val glyph: String,
    val x: Float = .5f,
    val y: Float = .5f
)

internal enum class FrameLook(val label: String,val background: Long,val border: Long) {
    Cream("Cream",0xFFF7EBD5,0xFF3B0718),
    Velvet("Velvet",0xFF16040B,0xFFDDB86B),
    Rose("Rose",0xFFF5DCE5,0xFF9C4564),
    White("White",0xFFFFFFFF,0xFF33262A)
}

internal enum class FilmLook(val label: String) {
    Natural("Natural"),
    Warm("Warm"),
    Noir("Noir"),
    Cool("Cool")
}

internal data class PhotoSourceWindow(val left: Float,val top: Float,val right: Float,val bottom: Float)

internal fun photoSourceWindow(
    photoWidth: Int,
    photoHeight: Int,
    targetAspect: Float,
    placement: PhotoPlacement
): PhotoSourceWindow {
    val aspect = targetAspect.coerceAtLeast(.001f)
    val photoAspect = photoWidth.toFloat()/photoHeight.coerceAtLeast(1)
    val baseWidth = if (photoAspect > aspect) photoHeight*aspect else photoWidth.toFloat()
    val baseHeight = if (photoAspect > aspect) photoHeight.toFloat() else photoWidth/aspect
    val zoom = placement.zoom.coerceIn(1f,4f)
    val cropWidth = baseWidth/zoom
    val cropHeight = baseHeight/zoom
    val maxLeft = (photoWidth-cropWidth).coerceAtLeast(0f)
    val maxTop = (photoHeight-cropHeight).coerceAtLeast(0f)
    val left = maxLeft/2 + placement.offsetX.coerceIn(-1f,1f)*maxLeft/2
    val top = maxTop/2 + placement.offsetY.coerceIn(-1f,1f)*maxTop/2
    return PhotoSourceWindow(left,top,left+cropWidth,top+cropHeight)
}

internal fun filmColorMatrix(look: FilmLook): FloatArray? = when (look) {
    FilmLook.Natural -> null
    FilmLook.Warm -> floatArrayOf(
        .393f,.769f,.189f,0f,0f,
        .349f,.686f,.168f,0f,0f,
        .272f,.534f,.131f,0f,0f,
        0f,0f,0f,1f,0f
    )
    FilmLook.Noir -> floatArrayOf(
        .213f,.715f,.072f,0f,0f,
        .213f,.715f,.072f,0f,0f,
        .213f,.715f,.072f,0f,0f,
        0f,0f,0f,1f,0f
    )
    FilmLook.Cool -> floatArrayOf(
        .88f,0f,0f,0f,0f,
        0f,1f,0f,0f,0f,
        0f,0f,1.12f,0f,0f,
        0f,0f,0f,1f,0f
    )
}
