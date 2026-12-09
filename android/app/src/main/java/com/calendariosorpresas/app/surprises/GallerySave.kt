package com.calendariosorpresas.app.surprises

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.calendariosorpresas.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

// "Existen las dos opciones, dejarlas solo en la app o descargarlas" (53): the
// photos and videos stay in the app, and the recipient can also save an opened
// one to the phone's gallery, in Pictures or Movies / "Calendario de Sorpresas".
// Storage hands the file out only once the day has opened, as for viewing it.

private const val GALLERY_FOLDER = "Calendario de Sorpresas"

/** The content type of a photo from its file name: the app uploads JPEG, the seed PNG. */
internal fun photoContentType(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
    "png" -> "image/png"
    "webp" -> "image/webp"
    else -> "image/jpeg"
}

/** Android 8 and 9 need the storage permission to add a file to the gallery; later versions do not. */
private fun needsStoragePermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
        PackageManager.PERMISSION_GRANTED

/**
 * Downloads the file at [path] and adds it to the gallery as a new item. On
 * Android 10 and later the item stays hidden (pending) until it is complete;
 * a failure removes it. Throws [com.google.firebase.storage.StorageException]
 * or [IOException].
 */
private suspend fun saveToGallery(context: Context, path: String, contentType: String) = withContext(Dispatchers.IO) {
    val isVideo = contentType.startsWith("video/")
    val resolver = context.contentResolver
    val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    val collection = when {
        modern && isVideo -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        modern -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        isVideo -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "sorpresa-${System.currentTimeMillis()}.${path.substringAfterLast('.')}")
        put(MediaStore.MediaColumns.MIME_TYPE, contentType)
        if (modern) {
            val base = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$base/$GALLERY_FOLDER")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
    }
    val item = resolver.insert(collection, values) ?: throw IOException("The gallery refused a new item")
    // Storage downloads to a file; the copy then goes into the gallery item.
    val scratch = File(context.cacheDir, "gallery/${System.nanoTime()}")
    try {
        scratch.parentFile?.mkdirs()
        downloadToFile(path, scratch)
        val output = resolver.openOutputStream(item) ?: throw IOException("The gallery item cannot be written")
        output.use { out -> scratch.inputStream().use { it.copyTo(out) } }
        if (modern) {
            resolver.update(item, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        }
    } catch (e: Exception) {
        resolver.delete(item, null, null)
        throw e
    } finally {
        scratch.delete()
    }
}

private enum class GalleryStatus { Idle, Saving, Saved, Failed, NoPermission }

/**
 * The recipient saves an opened photo or video to the phone's gallery. As the
 * boards draw it: an outlined button with the save arrow, a short «Guardar»
 * beside a photo (board Abrir-Fotos) and «Guardar el vídeo en el teléfono»
 * across the page under a video (board Abrir-Video), with how it went on a
 * line below.
 */
@Composable
internal fun SaveToGalleryButton(path: String, contentType: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember(path) { mutableStateOf(GalleryStatus.Idle) }
    val isVideo = contentType.startsWith("video/")

    fun save() {
        status = GalleryStatus.Saving
        scope.launch {
            status = try {
                saveToGallery(context, path, contentType)
                GalleryStatus.Saved
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("SaveToGallery", "Could not save $path to the gallery", e)
                GalleryStatus.Failed
            }
        }
    }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) save() else status = GalleryStatus.NoPermission
    }

    val label = if (isVideo) "Guardar el vídeo en el teléfono" else "Guardar la foto en el teléfono"
    Column(
        horizontalAlignment = if (isVideo) Alignment.Start else Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            enabled = status != GalleryStatus.Saving,
            onClick = {
                if (needsStoragePermission(context)) {
                    askPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    save()
                }
            },
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            contentPadding = PaddingValues(horizontal = 14.dp),
            // Beside a photo the button only says «Guardar»; TalkBack still hears what it saves.
            modifier = (if (isVideo) Modifier.fillMaxWidth().height(48.dp) else Modifier.height(44.dp))
                .semantics { contentDescription = label },
        ) {
            Icon(painterResource(R.drawable.media_download), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(if (isVideo) 10.dp else 8.dp))
            Text(
                if (isVideo) label else "Guardar",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        val message = when (status) {
            GalleryStatus.Idle -> null
            GalleryStatus.Saving -> if (isVideo) "Guardando el vídeo…" else "Guardando la foto…"
            GalleryStatus.Saved -> if (isVideo) "Guardado en tu galería." else "Guardada en tu galería."
            GalleryStatus.Failed -> "No se pudo guardar. Revisa tu conexión y el espacio del teléfono."
            GalleryStatus.NoPermission -> "Para guardar en la galería, la app necesita permiso para guardar archivos."
        }
        val mark = when (status) {
            GalleryStatus.Saving -> StatusMark.Working
            GalleryStatus.Saved -> StatusMark.Done
            else -> StatusMark.Problem
        }
        message?.let {
            MediaStatusLine(
                mark,
                it,
                // Beside a photo the line stays narrow, under its button.
                Modifier
                    .widthIn(max = if (isVideo) Dp.Infinity else 220.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
