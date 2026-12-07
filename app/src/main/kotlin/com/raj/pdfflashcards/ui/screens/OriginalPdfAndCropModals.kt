package com.raj.pdfflashcards.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.local.entity.PdfDocumentEntity
import com.raj.pdfflashcards.data.pdf.PdfPageRenderCache
import com.raj.pdfflashcards.ui.theme.BrandColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OriginalPdfViewerModal(
    document: PdfDocumentEntity,
    initialPage: Int,
    onDismiss: () -> Unit
) {
    var currentPage by remember { mutableIntStateOf(initialPage.coerceIn(1, document.pageCount.coerceAtLeast(1))) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(document.filePath, currentPage) {
        isLoading = true
        scale = 1f
        offset = Offset.Zero
        bitmap = PdfPageRenderCache.renderHighResPage(document.filePath, currentPage, 1800)
        isLoading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(document.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text("Page $currentPage of ${document.pageCount}", style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close") }
                },
                actions = {
                    IconButton(
                        enabled = currentPage > 1,
                        onClick = { currentPage-- }
                    ) { Icon(Icons.AutoMirrored.Rounded.NavigateBefore, "Previous Page") }
                    IconButton(
                        enabled = currentPage < document.pageCount,
                        onClick = { currentPage++ }
                    ) { Icon(Icons.AutoMirrored.Rounded.NavigateNext, "Next Page") }
                }
            )
        }
    ) { pad ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + pan else Offset.Zero
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        scale = if (scale > 1.2f) 1f else 2.2f
                        if (scale == 1f) offset = Offset.Zero
                    })
                },
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = Color.White)
            } else if (bitmap != null) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Original PDF Page $currentPage",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            } else {
                Text("Unable to render PDF page", color = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropDiagramModal(
    sourceCard: FlashcardEntity,
    pdfPath: String?,
    onDismiss: () -> Unit,
    onConfirmCrop: (left: Float, top: Float, right: Float, bottom: Float, note: String) -> Unit
) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var left by remember { mutableFloatStateOf(0.15f) }
    var top by remember { mutableFloatStateOf(0.20f) }
    var right by remember { mutableFloatStateOf(0.85f) }
    var bottom by remember { mutableFloatStateOf(0.65f) }
    var note by remember { mutableStateOf("Diagram from p.${sourceCard.sourcePageNumber}") }

    LaunchedEffect(sourceCard.id) {
        bitmap = if (pdfPath != null) {
            PdfPageRenderCache.renderHighResPage(pdfPath, sourceCard.sourcePageNumber, 1400)
        } else {
            BitmapFactory.decodeFile(sourceCard.imageFilePath)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Crop, null, tint = BrandColors.Purple)
                Spacer(Modifier.width(8.dp))
                Text("Crop Diagram to Image Card")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val bmp = bitmap
                if (bmp == null) {
                    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    val aspect = (bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)).coerceIn(0.4f, 1.8f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .background(Color.Black)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val l = left * size.width
                            val t = top * size.height
                            val w = (right - left).coerceAtLeast(0.05f) * size.width
                            val h = (bottom - top).coerceAtLeast(0.05f) * size.height
                            drawRect(
                                color = BrandColors.Cyan.copy(alpha = 0.20f),
                                topLeft = Offset(l, t),
                                size = Size(w, h)
                            )
                            drawRect(
                                color = BrandColors.Cyan,
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                    }
                }

                Text("Adjust crop boundaries:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Left ${(left * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(value = left, onValueChange = { left = it.coerceAtMost(right - 0.1f) })
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Right ${(right * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(value = right, onValueChange = { right = it.coerceAtLeast(left + 0.1f) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Top ${(top * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(value = top, onValueChange = { top = it.coerceAtMost(bottom - 0.1f) })
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Bottom ${(bottom * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(value = bottom, onValueChange = { bottom = it.coerceAtLeast(top + 0.1f) })
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Image card label / note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmCrop(left, top, right, bottom, note) }) {
                Text("Create Image Card")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
