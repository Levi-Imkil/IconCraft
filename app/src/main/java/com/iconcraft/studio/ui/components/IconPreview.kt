package com.iconcraft.studio.ui.components

import com.iconcraft.studio.ui.MainViewModel

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.iconcraft.studio.engine.StylePreset
import com.iconcraft.studio.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun RenderedAppIcon(
    viewModel: MainViewModel,
    app: InstalledAppInfo,
    renderVersion: Int,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val px = (size.value * 2.5f).toInt().coerceIn(96, 256)
    val bitmap by produceState<Bitmap?>(initialValue = null, app.componentName, renderVersion, px) {
        value = withContext(Dispatchers.Default) {
            viewModel.renderIconBitmap(app, px)
        }
    }

    Box(modifier = modifier.size(size)) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = app.label,
                modifier = Modifier.size(size)
            )
        } else {
            Surface(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(12.dp)),
                tonalElevation = 2.dp
            ) {}
        }
    }
}

@Composable
fun PresetPreviewIcon(
    viewModel: MainViewModel,
    preset: StylePreset,
    sampleComponent: String?,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, preset.id, sampleComponent) {
        value = withContext(Dispatchers.Default) {
            viewModel.renderPresetPreviewBitmap(preset, 128)
        }
    }

    Box(modifier = modifier.size(size)) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = preset.nameEn,
                modifier = Modifier.size(size)
            )
        } else {
            Surface(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(12.dp)),
                tonalElevation = 2.dp
            ) {}
        }
    }
}
