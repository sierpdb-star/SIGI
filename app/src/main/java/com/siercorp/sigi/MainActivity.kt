package com.siercorp.sigi

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.io.File
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val SIGI_URL = "https://vreaqwpvqobnsdmpvtbv.supabase.co"
private const val SIGI_PUBLIC_KEY = "sb_publishable_DmqMz8xVbG1f2juwvn4n-g_Oajoj0xN"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SigiHome() }
    }
}

@Composable
private fun SigiHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var cameraBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var shareUrl by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }
    var showingGallery by remember { mutableStateOf(false) }
    var records by remember { mutableStateOf(loadGallery(context)) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            cameraBitmap = null
            shareUrl = null
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
    }
    val cameraCapture = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            cameraBitmap = bitmap
            selectedUri = null
            shareUrl = null
        }
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("SIGI", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(8.dp))
                Text("Suas imagens, prontas para compartilhar.")
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { records = loadGallery(context); showingGallery = !showingGallery }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (showingGallery) "Fechar minha galeria" else "Minha galeria (" + records.size + ")")
                }
                if (showingGallery) {
                    Spacer(Modifier.height(12.dp))
                    GalleryPanel(records = records, onRefresh = { records = loadGallery(context) })
                }
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { cameraCapture.launch(null) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Abrir câmera") }
                    OutlinedButton(
                        onClick = { galleryPicker.launch(arrayOf("image/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Buscar na galeria") }
                }

                if (selectedUri != null || cameraBitmap != null) {
                    Spacer(Modifier.height(24.dp))
                    AsyncImage(
                        model = cameraBitmap ?: selectedUri,
                        contentDescription = "Imagem selecionada",
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            val uri = selectedUri
                            val bitmap = cameraBitmap
                            uploading = true
                            shareUrl = null
                            scope.launch {
                                try {
                                    val link = withContext(Dispatchers.IO) {
                                        uploadSigiImage(context, uri, bitmap)
                                    }
                                    saveGalleryRecord(context, uri, bitmap, link)
                                    records = loadGallery(context)
                                    shareUrl = link
                                    Toast.makeText(context, "Link criado e imagem salva na Minha galeria!", Toast.LENGTH_LONG).show()
                                } catch (error: Exception) {
                                    Toast.makeText(
                                        context,
                                        error.message ?: "Não foi possível enviar a imagem.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } finally {
                                    uploading = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !uploading,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (uploading) "Enviando imagem..." else "Gerar link da imagem")
                    }
                    if (shareUrl != null) {
                        Spacer(Modifier.height(12.dp))
                        Text("Link pronto! Ele ficará disponível por 30 dias.")
                        Text(shareUrl!!, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Link SIGI", shareUrl))
                                Toast.makeText(context, "Link copiado!", Toast.LENGTH_SHORT).show()
                            }) { Text("Copiar link") }
                            Button(onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareUrl)
                                }
                                context.startActivity(Intent.createChooser(send, "Compartilhar imagem"))
                            }) { Text("Compartilhar") }
                        }
                    }
                } else {
                    Spacer(Modifier.height(24.dp))
                    Text("Tire uma foto ou escolha uma imagem da galeria.")
                }
            }
        }
    }
}

private fun uploadSigiImage(
    context: Context,
    uri: Uri?,
    bitmap: Bitmap?
): String {
    val mimeType = if (bitmap != null) {
        "image/jpeg"
    } else {
        context.contentResolver.getType(uri!!) ?: "image/jpeg"
    }
    require(mimeType in setOf("image/jpeg", "image/png", "image/webp", "image/gif")) {
        "Formato não suportado. Use JPG, PNG, WebP ou GIF."
    }
    val imageBytes = if (bitmap != null) {
        ByteArrayOutputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
            output.toByteArray()
        }
    } else {
        context.contentResolver.openInputStream(uri!!)?.use { it.readBytes() }
            ?: throw IllegalStateException("Não foi possível ler a imagem selecionada.")
    }
    require(imageBytes.isNotEmpty() && imageBytes.size <= 20 * 1024 * 1024) {
        "A imagem precisa ter até 20 MB."
    }

    val boundary = "----SIGI-${System.currentTimeMillis()}"
    val extension = when (mimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> "jpg"
    }
    val connection = (URL("$SIGI_URL/functions/v1/sigi-share").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 30000
        readTimeout = 60000
        doOutput = true
        setRequestProperty("apikey", SIGI_PUBLIC_KEY)
        setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
    }

    try {
        DataOutputStream(connection.outputStream).use { output ->
            output.writeBytes("--$boundary\r\n")
            output.writeBytes("Content-Disposition: form-data; name=\"image\"; filename=\"sigi-image.$extension\"\r\n")
            output.writeBytes("Content-Type: $mimeType\r\n\r\n")
            output.write(imageBytes)
            output.writeBytes("\r\n--$boundary--\r\n")
            output.flush()
        }
        val status = connection.responseCode
        val responseText = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (status !in 200..299) {
            val message = runCatching { JSONObject(responseText).optString("error") }.getOrNull()
            throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "Falha no envio (HTTP $status).")
        }
        return JSONObject(responseText).getString("share_url")
    } finally {
        connection.disconnect()
    }
}


private data class GalleryEntry(val id: String, val fileName: String, val link: String, val createdAt: Long, val expiresAt: Long)
private const val SIGI_GALLERY_PREFS = "sigi_gallery"
private const val SIGI_GALLERY_KEY = "entries"

@Composable
private fun GalleryPanel(records: List<GalleryEntry>, onRefresh: () -> Unit) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Imagens enviadas", style = MaterialTheme.typography.titleLarge)
        if (records.isEmpty()) {
            Text("Ainda não há imagens enviadas neste aparelho.")
        } else {
            records.sortedByDescending { it.createdAt }.forEach { entry ->
                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        AsyncImage(model = File(context.filesDir, entry.fileName), contentDescription = "Imagem salva na galeria",
                            modifier = Modifier.fillMaxWidth().height(150.dp), contentScale = ContentScale.Fit)
                        val sentDate = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(entry.createdAt))
                        val expiryDate = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(entry.expiresAt))
                        Text("Enviada: $sentDate")
                        Text("Validade: até $expiryDate")
                        Text(entry.link, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Link SIGI", entry.link))
                                Toast.makeText(context, "Link copiado!", Toast.LENGTH_SHORT).show()
                            }) { Text("Copiar") }
                            Button(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(entry.link))) }) { Text("Abrir") }
                            OutlinedButton(onClick = {
                                File(context.filesDir, entry.fileName).delete()
                                saveGallery(context, loadGallery(context).filterNot { it.id == entry.id })
                                onRefresh()
                                Toast.makeText(context, "Registro removido. A imagem na nuvem continua até vencer.", Toast.LENGTH_LONG).show()
                            }) { Text("Remover") }
                        }
                    }
                }
            }
        }
    }
}

private fun saveGalleryRecord(context: Context, uri: Uri?, bitmap: Bitmap?, link: String) {
    val bytes = if (bitmap != null) {
        ByteArrayOutputStream().use { output -> bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output); output.toByteArray() }
    } else {
        context.contentResolver.openInputStream(uri!!)?.use { it.readBytes() }
            ?: throw IllegalStateException("Não foi possível salvar a miniatura.")
    }
    val mime = if (bitmap != null) "image/jpeg" else context.contentResolver.getType(uri!!) ?: "image/jpeg"
    val extension = when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; else -> "jpg" }
    val id = UUID.randomUUID().toString()
    val folder = File(context.filesDir, "sigi_gallery").apply { mkdirs() }
    val name = "sigi_gallery/$id.$extension"
    File(folder, "$id.$extension").writeBytes(bytes)
    val now = System.currentTimeMillis()
    saveGallery(context, loadGallery(context) + GalleryEntry(id, name, link, now, now + 30L * 24 * 60 * 60 * 1000))
}

private fun loadGallery(context: Context): List<GalleryEntry> {
    val prefs = context.getSharedPreferences(SIGI_GALLERY_PREFS, Context.MODE_PRIVATE)
    val array = runCatching { JSONArray(prefs.getString(SIGI_GALLERY_KEY, "[]")) }.getOrDefault(JSONArray())
    val now = System.currentTimeMillis()
    val found = mutableListOf<GalleryEntry>()
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val entry = runCatching {
            GalleryEntry(item.getString("id"), item.getString("fileName"), item.getString("link"), item.getLong("createdAt"), item.getLong("expiresAt"))
        }.getOrNull() ?: continue
        if (entry.expiresAt > now && File(context.filesDir, entry.fileName).exists()) found.add(entry)
        else File(context.filesDir, entry.fileName).delete()
    }
    if (found.size != array.length()) saveGallery(context, found)
    return found
}

private fun saveGallery(context: Context, entries: List<GalleryEntry>) {
    val array = JSONArray()
    entries.forEach { entry -> array.put(JSONObject().apply {
        put("id", entry.id); put("fileName", entry.fileName); put("link", entry.link)
        put("createdAt", entry.createdAt); put("expiresAt", entry.expiresAt)
    }) }
    context.getSharedPreferences(SIGI_GALLERY_PREFS, Context.MODE_PRIVATE).edit().putString(SIGI_GALLERY_KEY, array.toString()).apply()
}
