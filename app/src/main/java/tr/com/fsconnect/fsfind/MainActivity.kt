package tr.com.fsconnect.fsfind

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

data class DosyaBilgi(
    val file: File,
    val isim: String,
    val yol: String,
    val boyut: String,
    val tarihStr: String,
    val zaman: Long,
    val kategori: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0F172A)) {
                    FSFindEkrani()
                }
            }
        }
    }
}

@Composable
fun FSFindEkrani() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var izinVar by remember {
        mutableStateOf(
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true
            } catch (_: Exception) {
                false
            }
        )
    }
    var arama by remember { mutableStateOf("") }
    var seciliKategori by remember { mutableStateOf("Tümü") }
    var dosyalar by remember { mutableStateOf<List<DosyaBilgi>>(emptyList()) }
    var taraniyor by remember { mutableStateOf(false) }
    var hataMesaji by remember { mutableStateOf<String?>(null) }
    var secilenYollar by remember { mutableStateOf<Set<String>>(emptySet()) }
    val secimModu = secilenYollar.isNotEmpty()

    fun tara() {
        scope.launch {
            taraniyor = true
            hataMesaji = null
            try {
                val sonuc = withContext(Dispatchers.IO) {
                    val kok = Environment.getExternalStorageDirectory()
                    val hedefKlasorler = listOf(
                        File(kok, "Download"),
                        File(kok, "Pictures"),
                        File(kok, "DCIM"),
                        File(kok, "Documents"),
                        File(kok, "Movies"),
                        File(kok, "Android/media/com.whatsapp/WhatsApp/Media"),
                        File(kok, "WhatsApp/Media"),
                        File(kok, "Android/media/com.whatsapp.w4b/WhatsApp Business/Media"),
                        File(kok, "Android/media/org.telegram.messenger/Telegram")
                    )
                    val atlanacak = setOf(".Statuses", "WhatsApp Stickers", "WhatsApp Animated Gifs", ".Shared", "Thumbnails", "cache")
                    val hamListe = mutableListOf<Pair<File, Long>>()
                    for (klasor in hedefKlasorler) {
                        try {
                            if (!klasor.exists() || !klasor.canRead()) continue
                            klasor.walkTopDown()
                                .onEnter { dir -> dir.name !in atlanacak && !dir.name.startsWith(".") }
                                .onFail { _, _ -> }
                                .maxDepth(3)
                                .forEach { f ->
                                    try {
                                        if (f.isFile && !f.name.startsWith(".")) {
                                            hamListe.add(f to f.lastModified())
                                        }
                                    } catch (_: Exception) {}
                                }
                        } catch (_: Exception) {}
                    }
                    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                    hamListe
                        .sortedByDescending { it.second }
                        .take(250)
                        .map { (f, zaman) ->
                            val ext = f.extension.lowercase(Locale.getDefault())
                            val kat = when (ext) {
                                "jpg", "jpeg", "png", "webp", "gif" -> "Resimler"
                                "mp4", "mkv", "mov", "avi" -> "Videolar"
                                "pdf", "apk", "rar", "zip", "doc", "docx", "xls", "xlsx", "txt" -> "Belgeler"
                                else -> "Diğer"
                            }
                            val kb = f.length() / 1024.0
                            val boyut = if (kb > 1024) String.format(Locale.US, "%.1f MB", kb / 1024.0) else String.format(Locale.US, "%.0f KB", kb)
                            DosyaBilgi(
                                file = f,
                                isim = f.name,
                                yol = f.absolutePath,
                                boyut = boyut,
                                tarihStr = sdf.format(Date(zaman)),
                                zaman = zaman,
                                kategori = kat
                            )
                        }
                }
                dosyalar = sonuc
                val mevcutYollar = sonuc.map { it.yol }.toSet()
                secilenYollar = secilenYollar.intersect(mevcutYollar)
            } catch (e: Exception) {
                hataMesaji = e.message ?: "Tarama hatası"
            } finally {
                taraniyor = false
            }
        }
    }

    LaunchedEffect(izinVar) {
        if (izinVar) tara()
    }

    val filtreli = dosyalar.filter {
        (seciliKategori == "Tümü" || it.kategori == seciliKategori) &&
            (arama.isBlank() || it.isim.contains(arama, ignoreCase = true) || it.yol.contains(arama, ignoreCase = true))
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        if (secimModu) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E3A8A))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { secilenYollar = emptySet() }) {
                        Icon(Icons.Default.Close, contentDescription = "İptal", tint = Color.White)
                    }
                    Text("${secilenYollar.size} seçildi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val gorunenYollar = filtreli.map { it.yol }.toSet()
                        secilenYollar = if (secilenYollar.containsAll(gorunenYollar) && gorunenYollar.isNotEmpty()) {
                            emptySet()
                        } else {
                            gorunenYollar
                        }
                    }) {
                        Text("Tümü", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = {
                        try {
                            val seciliDosyalar = dosyalar.filter { it.yol in secilenYollar }
                            val uriler = ArrayList<Uri>()
                            for (d in seciliDosyalar) {
                                uriler.add(
                                    FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        d.file
                                    )
                                )
                            }
                            if (uriler.isNotEmpty()) {
                                val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                    type = "*/*"
                                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uriler)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "${uriler.size} dosya paylaş"))
                            }
                        } catch (e: Exception) {
                            Toast.makeText(context, "Toplu paylaşım hatası: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Toplu Paylaş", tint = Color(0xFF38BDF8))
                    }
                    IconButton(onClick = {
                        val hedefler = dosyalar.filter { it.yol in secilenYollar }
                        val hedefYollar = secilenYollar
                        secilenYollar = emptySet()
                        dosyalar = dosyalar.filterNot { it.yol in hedefYollar }
                        scope.launch {
                            val silinen = withContext(Dispatchers.IO) {
                                var say = 0
                                for (d in hedefler) {
                                    try {
                                        if (d.file.delete()) say++
                                    } catch (_: Exception) {}
                                }
                                say
                            }
                            Toast.makeText(context, "$silinen dosya silindi", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Toplu Sil", tint = Color(0xFFF87171))
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("FS Find — Son Dosyalar", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = {
                    izinVar = try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true
                    } catch (_: Exception) {
                        false
                    }
                    if (izinVar) tara()
                }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Yenile", tint = Color(0xFF38BDF8))
                }
            }
        }

        if (hataMesaji != null) {
            Text("Hata: $hataMesaji", color = Color(0xFFF87171), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        }

        if (!izinVar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Tüm dosyalara erişim izni gerekiyor", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Download, Pictures, DCIM, Documents ve WhatsApp klasörlerini taramak için izin verin.", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = {
                        try {
                            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                        }
                    }) {
                        Text("İzin Ver")
                    }
                }
            }
        }

        OutlinedTextField(
            value = arama,
            onValueChange = { arama = it },
            placeholder = { Text("Dosya adı ara...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            listOf("Tümü", "Resimler", "Videolar", "Belgeler").forEach { kat ->
                FilterChip(
                    selected = seciliKategori == kat,
                    onClick = { seciliKategori = kat },
                    label = { Text(kat, fontSize = 12.sp) }
                )
            }
        }

        if (taraniyor) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF38BDF8))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtreli, key = { it.yol }) { d ->
                    val seciliMi = d.yol in secilenYollar
                    DosyaSatiri(
                        d = d,
                        context = context,
                        seciliMi = seciliMi,
                        secimModu = secimModu,
                        onSecimDegis = {
                            secilenYollar = if (seciliMi) secilenYollar - d.yol else secilenYollar + d.yol
                        },
                        onSilindi = { dosyalar = dosyalar.filterNot { it.yol == d.yol } }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DosyaSatiri(
    d: DosyaBilgi,
    context: Context,
    seciliMi: Boolean,
    secimModu: Boolean,
    onSecimDegis: () -> Unit,
    onSilindi: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (seciliMi) Color(0xFF1E3A5F) else Color(0xFF1E293B))
            .combinedClickable(
                onClick = {
                    if (secimModu) {
                        onSecimDegis()
                    } else {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("yol", d.yol))
                        Toast.makeText(context, "Yol kopyalandı:\n${d.yol}", Toast.LENGTH_SHORT).show()
                    }
                },
                onLongClick = { onSecimDegis() }
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = seciliMi,
            onCheckedChange = { onSecimDegis() },
            colors = CheckboxDefaults.colors(checkedColor = Color(0xFF38BDF8), uncheckedColor = Color(0xFF64748B))
        )

        if (d.kategori == "Resimler") {
            AsyncImage(
                model = d.file,
                contentDescription = d.isim,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp))
            )
        } else {
            Box(
                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF334155)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (d.kategori) {
                        "Videolar" -> Icons.Default.VideoFile
                        "Belgeler" -> Icons.Default.Description
                        else -> Icons.Default.InsertDriveFile
                    },
                    contentDescription = null,
                    tint = Color(0xFF38BDF8)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(d.isim, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
            Text("${d.tarihStr} • ${d.boyut}", color = Color(0xFF94A3B8), fontSize = 12.sp)
            Text(
                d.file.parent?.replace("/storage/emulated/0", "") ?: "",
                color = Color(0xFF38BDF8),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!secimModu) {
            IconButton(onClick = {
                try {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        d.file
                    )
                    val mime = when (d.kategori) {
                        "Resimler" -> "image/*"
                        "Videolar" -> "video/*"
                        else -> "*/*"
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Paylaş: ${d.isim}"))
                } catch (e: Exception) {
                    Toast.makeText(context, "Paylaşılamadı: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }) {
                Icon(Icons.Default.Share, contentDescription = "Paylaş", tint = Color(0xFF38BDF8))
            }

            IconButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("yol", d.yol))
                Toast.makeText(context, "Tam yol kopyalandı!", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Yolu Kopyala", tint = Color(0xFFCBD5E1))
            }

            IconButton(onClick = {
                try {
                    if (d.file.delete()) {
                        Toast.makeText(context, "Silindi: ${d.isim}", Toast.LENGTH_SHORT).show()
                        onSilindi()
                    }
                } catch (_: Exception) {}
            }) {
                Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color(0xFFF87171))
            }
        }
    }
}
