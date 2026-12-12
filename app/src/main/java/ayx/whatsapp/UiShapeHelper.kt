package ayx.whatsapp

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap

private val defaultShapeCache = ConcurrentHashMap<Int, RoundedCornerShape>()
private val styledShapeCache = ConcurrentHashMap<String, RoundedCornerShape>()

/**
 * Maps a hardcoded corner size to the active UI style's equivalent.
 * Cached to avoid allocating new RoundedCornerShape objects across LazyColumn recompositions.
 */
fun uiShapeFor(originalDp: Int): RoundedCornerShape {
    val styleId = UiStyleStore.uiStyle.value
    // Original style: preserve exact original corners - DO NOT MODIFY
    if (styleId == "default") {
        return defaultShapeCache.getOrPut(originalDp) { RoundedCornerShape(originalDp.dp) }
    }
    val tier = when {
        originalDp >= 20 -> 2
        originalDp >= 12 -> 1
        else -> 0
    }
    return styledShapeCache.getOrPut("$styleId:$tier") {
        val style = uiStyleById(styleId)
        when (tier) {
            2 -> RoundedCornerShape(style.cardCorner)
            1 -> RoundedCornerShape(style.buttonCorner)
            else -> RoundedCornerShape(style.chipCorner)
        }
    }
}
