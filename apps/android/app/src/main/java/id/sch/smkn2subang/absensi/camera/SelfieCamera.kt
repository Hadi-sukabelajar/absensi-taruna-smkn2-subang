package id.sch.smkn2subang.absensi.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Kamera depan CameraX untuk selfie langsung. Tidak ada pilihan galeri.
 *
 * Hasil jepretan diproses di perangkat: orientasi EXIF diperbaiki, sisi
 * terpanjang diperkecil ke ±1024 px, lalu disimpan JPEG kualitas ±80 di
 * cache aplikasi (bukan galeri publik). Berkas mentah dihapus setelah
 * diproses; berkas hasil dihapus pemanggil setelah terkirim/gagal alur.
 */
@Composable
fun SelfieCamera(
    enabled: Boolean,
    onSelfieReady: (File?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var capturedFile by remember { mutableStateOf<File?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            cameraProvider?.unbindAll()
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val bitmap = capturedBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Pratinjau selfie",
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(18.dp)),
            )
            OutlinedButton(
                enabled = enabled && !busy,
                onClick = {
                    capturedFile?.delete()
                    capturedFile = null
                    capturedBitmap = null
                    errorMessage = null
                    onSelfieReady(null)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("Ambil Ulang Selfie")
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }.also { previewView ->
                        val future = ProcessCameraProvider.getInstance(ctx)
                        future.addListener(
                            {
                                try {
                                    val provider = future.get()
                                    cameraProvider = provider
                                    if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                        errorMessage =
                                            "Kamera depan tidak ditemukan di perangkat ini."
                                        return@addListener
                                    }
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val capture = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                        .build()
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_FRONT_CAMERA,
                                        preview,
                                        capture,
                                    )
                                    imageCapture = capture
                                } catch (e: Exception) {
                                    errorMessage =
                                        "Kamera tidak dapat dibuka. Tutup aplikasi kamera lain lalu coba lagi."
                                }
                            },
                            ContextCompat.getMainExecutor(ctx),
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Button(
                enabled = enabled && !busy && imageCapture != null,
                onClick = {
                    val capture = imageCapture ?: return@Button
                    busy = true
                    errorMessage = null
                    takeSelfie(
                        context = context,
                        imageCapture = capture,
                        onSuccess = { file, processedBitmap ->
                            busy = false
                            capturedFile = file
                            capturedBitmap = processedBitmap
                            onSelfieReady(file)
                        },
                        onError = { message ->
                            busy = false
                            errorMessage = message
                            onSelfieReady(null)
                        },
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(if (busy) "Memproses selfie..." else "Ambil Selfie")
            }
        }

        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

private fun takeSelfie(
    context: Context,
    imageCapture: ImageCapture,
    onSuccess: (File, Bitmap) -> Unit,
    onError: (String) -> Unit,
) {
    val rawFile = File(context.cacheDir, "selfie-mentah-${System.currentTimeMillis()}.jpg")
    val options = ImageCapture.OutputFileOptions.Builder(rawFile).build()
    imageCapture.takePicture(
        options,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                CoroutineScope(Dispatchers.Main).launch {
                    try {
                        val (file, bitmap) = withContext(Dispatchers.IO) {
                            processSelfie(context, rawFile)
                        }
                        onSuccess(file, bitmap)
                    } catch (e: Exception) {
                        rawFile.delete()
                        onError("Selfie gagal diproses. Coba ambil ulang.")
                    }
                }
            }

            override fun onError(exception: ImageCaptureException) {
                rawFile.delete()
                onError("Gagal mengambil selfie. Pastikan kamera tidak dipakai aplikasi lain.")
            }
        },
    )
}

/** Perbaiki orientasi, perkecil, dan kompres JPEG; hapus berkas mentah. */
private fun processSelfie(context: Context, rawFile: File): Pair<File, Bitmap> {
    try {
        val orientation = ExifInterface(rawFile).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(rawFile.absolutePath, bounds)
        var sampleSize = 1
        while (
            max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= MAX_DIMENSION_PX
        ) {
            sampleSize *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            rawFile.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sampleSize },
        ) ?: throw IllegalStateException("Foto tidak dapat dibaca")

        val rotated = rotateBitmap(decoded, orientation)
        if (rotated !== decoded) decoded.recycle()
        val scaled = scaleBitmap(rotated, MAX_DIMENSION_PX)
        if (scaled !== rotated) rotated.recycle()

        val outputFile = File(context.cacheDir, "selfie-absensi.jpg")
        FileOutputStream(outputFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        }
        return outputFile to scaled
    } finally {
        rawFile.delete()
    }
}

private fun rotateBitmap(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

private fun scaleBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
    val longest = max(bitmap.width, bitmap.height)
    if (longest <= maxDimension) return bitmap
    val ratio = maxDimension.toFloat() / longest.toFloat()
    val width = max(1, (bitmap.width * ratio).toInt())
    val height = max(1, (bitmap.height * ratio).toInt())
    return Bitmap.createScaledBitmap(bitmap, width, height, true)
}

private const val MAX_DIMENSION_PX = 1024
private const val JPEG_QUALITY = 80
