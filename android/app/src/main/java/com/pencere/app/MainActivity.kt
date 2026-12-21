package com.pencere.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PencereTheme { Root() } }
    }

    override fun onResume() {
        super.onResume()
        WidgetWorker.refreshNow(this)
    }
}

private val Brand = Color(0xFFFF6B4A)

@Composable
fun PencereTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Brand) else lightColorScheme(primary = Brand)
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun Root() {
    val context = LocalContext.current
    var signedIn by remember { mutableStateOf(Repo.uid != null) }
    Surface(Modifier.fillMaxSize()) {
        if (!signedIn) {
            AuthScreen(onDone = {
                signedIn = true
                WidgetWorker.refreshNow(context)
            })
        } else {
            MainScreen(onSignOut = {
                Repo.signOut()
                WidgetUpdater.save(context, null)
                signedIn = false
            })
        }
    }
}

// ---------------- Giriş / Kayıt ----------------

@Composable
fun AuthScreen(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var isSignUp by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(48.dp))
        Text(
            "Pencere",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text("Arkadaşlarının anları, ana ekranında.", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = email, onValueChange = { email = it },
            label = { Text("E-posta") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = password, onValueChange = { password = it },
            label = { Text("Şifre (en az 6 karakter)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        if (isSignUp) {
            OutlinedTextField(
                value = username, onValueChange = { username = it.lowercase().trim() },
                label = { Text("Kullanıcı adı") }, prefix = { Text("@") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Button(
            onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        if (isSignUp) Repo.signUp(email, password, username) else Repo.signIn(email, password)
                        onDone()
                    } catch (e: Exception) {
                        error = e.userMessage()
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy && email.isNotBlank() && password.length >= 6 && (!isSignUp || username.isNotBlank()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (busy) "Bekle…" else if (isSignUp) "Hesap oluştur" else "Giriş yap")
        }
        TextButton(onClick = { isSignUp = !isSignUp; error = null }, modifier = Modifier.fillMaxWidth()) {
            Text(if (isSignUp) "Hesabın var mı? Giriş yap" else "Yeni hesap oluştur")
        }
    }
}

// ---------------- Ana ekran ----------------

@Composable
fun MainScreen(onSignOut: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var profile by remember { mutableStateOf<Profile?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        try {
            val p = Repo.myProfile()
            profile = p
            loadError = if (p == null) "Profil bulunamadı. Çıkış yapıp tekrar dene." else null
        } catch (e: Exception) {
            loadError = e.userMessage()
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Text("🪟") }, label = { Text("Pencere") },
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1; reload++ },
                    icon = { Text("👥") }, label = { Text("Arkadaşlar") },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val p = profile
            val err = loadError
            when {
                p != null && tab == 0 -> HomeScreen(p)
                p != null -> FriendsScreen(p, onChanged = { reload++ }, onSignOut = onSignOut)
                err != null -> Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(err)
                    Button(onClick = { reload++ }) { Text("Tekrar dene") }
                    TextButton(onClick = onSignOut) { Text("Çıkış yap") }
                }
                else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
fun HomeScreen(profile: Profile) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photos by remember { mutableStateOf<List<InboxPhoto>>(emptyList()) }
    var draft by remember { mutableStateOf<ByteArray?>(null) }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var toDelete by remember { mutableStateOf<InboxPhoto?>(null) }

    // Uygulama açıkken gelen fotoğraflar anında görünür ve widget da hemen güncellenir.
    DisposableEffect(profile.uid) {
        val registration = Repo.listenInbox(40) { list ->
            photos = list
            list.firstOrNull()?.let { WidgetUpdater.save(context, it) }
        }
        onDispose { registration?.remove() }
    }

    fun usePhoto(uri: Uri) {
        scope.launch {
            try {
                draft = withContext(Dispatchers.IO) { ImageUtil.loadAndCompress(context, uri) }
            } catch (e: Exception) {
                toast(context, e.userMessage())
            }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        if (ok && uri != null) usePhoto(uri)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) usePhoto(uri)
    }

    val currentDraft = draft
    if (currentDraft != null) {
        SendScreen(profile, currentDraft, onClose = { draft = null })
        return
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    try {
                        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                        val file = File(dir, "shot_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        cameraUri = uri
                        camera.launch(uri)
                    } catch (e: Exception) {
                        toast(context, "Kamera açılamadı")
                    }
                },
                modifier = Modifier.weight(1f),
            ) { Text("📷  Fotoğraf çek") }
            OutlinedButton(
                onClick = {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            ) { Text("Galeri") }
        }
        Spacer(Modifier.height(12.dp))

        if (profile.friends.isEmpty()) {
            Hint("Önce Arkadaşlar sekmesinden birini ekle. Fotoğraflar sadece arkadaşlarına gider.")
        }
        if (photos.isEmpty()) {
            Hint("Henüz gelen fotoğraf yok. (Bir fotoğrafı silmek için üstüne basılı tut.)\n\nİpucu: Ana ekranda boş bir yere basılı tut → Widget'lar → Pencere. Arkadaşlarının fotoğrafları orada görünecek.")
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(photos, key = { it.id }) { photo ->
                PhotoCard(photo, onLongPress = { toDelete = photo })
            }
        }
    }

    toDelete?.let { photo ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Fotoğrafı sil?") },
            text = { Text("@${photo.fromName} gönderdiği bu fotoğraf senin kutundan silinecek.") },
            confirmButton = {
                TextButton(onClick = {
                    toDelete = null
                    scope.launch {
                        try { Repo.deletePhoto(photo.id) } catch (e: Exception) { toast(context, e.userMessage()) }
                    }
                }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun Hint(text: String) {
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(text, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoCard(photo: InboxPhoto, onLongPress: () -> Unit) {
    val image = remember(photo.id) { ImageUtil.decode(photo.bytes)?.asImageBitmap() }
    Card(Modifier.combinedClickable(onClick = {}, onLongClickLabel = "Sil", onLongClick = onLongPress)) {
        Column {
            if (image != null) {
                Image(
                    bitmap = image, contentDescription = "@${photo.fromName} fotoğrafı",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                )
            }
            Text(
                "@${photo.fromName} · ${timeAgo(photo.createdAt?.toDate()?.time)}",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(8.dp),
            )
        }
    }
}

@Composable
fun SendScreen(profile: Profile, jpeg: ByteArray, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val image = remember(jpeg) { ImageUtil.decode(jpeg)?.asImageBitmap() }
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var selected by remember { mutableStateOf(profile.friends.toSet()) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(profile.friends) { names = Repo.usernames(profile.friends) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (image != null) {
            Image(
                bitmap = image, contentDescription = "Gönderilecek fotoğraf",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp)),
            )
        }
        Text("Kime gönderilsin?", style = MaterialTheme.typography.titleMedium)
        if (profile.friends.isEmpty()) Text("Henüz arkadaşın yok. Önce Arkadaşlar sekmesinden ekle.")
        profile.friends.forEach { friend ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable {
                    selected = if (friend in selected) selected - friend else selected + friend
                },
            ) {
                Checkbox(
                    checked = friend in selected,
                    onCheckedChange = { on -> selected = if (on) selected + friend else selected - friend },
                )
                Text("@${names[friend] ?: "…"}")
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onClose, enabled = !busy) { Text("Vazgeç") }
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            Repo.sendPhoto(jpeg, selected)
                            toast(context, "Gönderildi ✨")
                            onClose()
                        } catch (e: Exception) {
                            toast(context, e.userMessage())
                            busy = false
                        }
                    }
                },
                enabled = !busy && selected.isNotEmpty(),
                modifier = Modifier.weight(1f),
            ) { Text(if (busy) "Gönderiliyor…" else "Gönder (${selected.size})") }
        }
    }
}

// ---------------- Arkadaşlar ----------------

@Composable
fun FriendsScreen(profile: Profile, onChanged: () -> Unit, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var requests by remember { mutableStateOf<List<FriendRequest>>(emptyList()) }
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var toRemove by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile, refresh) {
        try {
            requests = Repo.pendingRequests()
            names = Repo.usernames(profile.friends)
        } catch (e: Exception) {
            toast(context, e.userMessage())
        }
    }

    fun run(success: String?, action: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                action()
                success?.let { toast(context, it) }
                refresh++
                onChanged()
            } catch (e: Exception) {
                toast(context, e.userMessage())
            } finally {
                busy = false
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(Modifier.padding(top = 16.dp)) {
                Text("Kullanıcı adın: @${profile.username}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Arkadaşların seni bu adla ekleyebilir.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it.lowercase().trim() },
                    label = { Text("Arkadaş ekle") }, prefix = { Text("@") }, singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val name = input
                        input = ""
                        run("İstek gönderildi") { Repo.sendFriendRequest(name) }
                    },
                    enabled = !busy && input.isNotBlank(),
                ) { Text("Ekle") }
            }
        }

        if (requests.isNotEmpty()) {
            item { SectionTitle("Gelen istekler") }
            items(requests, key = { "req-" + it.fromUid }) { req ->
                Card {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("@${req.fromName}", Modifier.weight(1f))
                        TextButton(onClick = { run(null) { Repo.declineRequest(req.fromUid) } }, enabled = !busy) {
                            Text("Reddet")
                        }
                        Button(
                            onClick = { run("Artık arkadaşsınız 🎉") { Repo.acceptRequest(req.fromUid) } },
                            enabled = !busy,
                        ) { Text("Kabul et") }
                    }
                }
            }
        }

        item { SectionTitle("Arkadaşların (${profile.friends.size})") }
        if (profile.friends.isEmpty()) {
            item { Text("Henüz kimse yok. Yukarıdan kullanıcı adıyla ekle.") }
        }
        items(profile.friends, key = { "f-$it" }) { friend ->
            Card {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("@${names[friend] ?: "…"}", Modifier.weight(1f))
                    TextButton(onClick = { toRemove = friend }, enabled = !busy) { Text("Çıkar") }
                }
            }
        }
        item {
            Column(Modifier.padding(vertical = 24.dp)) {
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Çıkış yap") }
            }
        }
    }

    toRemove?.let { friend ->
        AlertDialog(
            onDismissRequest = { toRemove = null },
            title = { Text("Arkadaşlıktan çıkar?") },
            text = { Text("@${names[friend] ?: ""} artık sana fotoğraf gönderemeyecek, sen de ona.") },
            confirmButton = {
                TextButton(onClick = {
                    toRemove = null
                    run("Çıkarıldı") { Repo.removeFriend(friend) }
                }) { Text("Çıkar") }
            },
            dismissButton = { TextButton(onClick = { toRemove = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp),
    )
}
