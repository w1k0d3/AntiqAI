@file:OptIn(ExperimentalMaterial3Api::class)

package com.antiqai.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- theme

@Composable
fun AntiqTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Color(0xFFE0B84F),
            onPrimary = Color(0xFF2B2118),
            secondary = Color(0xFFC9A66B),
            background = Color(0xFF17130E),
            surface = Color(0xFF17130E),
            surfaceVariant = Color(0xFF30281E)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF7A5C12),
            onPrimary = Color.White,
            secondary = Color(0xFF8C6D3F),
            background = Color(0xFFFBF7EF),
            surface = Color(0xFFFBF7EF),
            surfaceVariant = Color(0xFFEDE4D3)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

// ---------------------------------------------------------------- helpers

private fun money(v: Double, cur: String): String {
    val sym = when (cur.uppercase()) {
        "EUR" -> "€"
        "USD" -> "$"
        "GBP" -> "£"
        else -> cur.uppercase() + " "
    }
    return sym + String.format(Locale.getDefault(), "%,.0f", v)
}

private fun priceRange(r: AppraisalResult): String? =
    if (r.priceHigh > 0) "${money(r.priceLow, r.currency)} – ${money(r.priceHigh, r.currency)}" else null

private fun dateText(ms: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(ms))

@Composable
fun Thumb(path: String, size: Dp, modifier: Modifier = Modifier) {
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value = withContext(Dispatchers.IO) { ImageUtils.thumb(path, 400)?.asImageBitmap() }
    }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    number: Boolean = false,
    lines: Int = 1,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = modifier,
        enabled = enabled,
        singleLine = lines == 1,
        minLines = lines,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text)
    )
}

// ---------------------------------------------------------------- root

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    BackHandler(enabled = vm.screen != Screen.HOME && !vm.loading) { vm.screen = Screen.HOME }
    when (vm.screen) {
        Screen.HOME -> HomeScreen(vm)
        Screen.NEW -> NewScreen(vm)
        Screen.RESULT -> ResultScreen(vm)
        Screen.SETTINGS -> SettingsScreen(vm)
    }
}

// ---------------------------------------------------------------- home

@Composable
fun HomeScreen(vm: AppViewModel) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AntiqAI", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { vm.screen = Screen.SETTINGS }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { vm.startNew() },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("New appraisal") }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .padding(pad)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (vm.apiKey.isBlank()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("One step first", fontWeight = FontWeight.Bold)
                            Text("AntiqAI needs your Anthropic API key to identify and price items.")
                            Button(onClick = { vm.screen = Screen.SETTINGS }) { Text("Open settings") }
                        }
                    }
                }
            }
            if (vm.history.isEmpty()) {
                item {
                    Text(
                        "No appraisals yet. Tap New appraisal, add 3 to 4 photos, enter size, weight and material, and get an identification with a price estimate.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(vm.history.toList(), key = { it.id }) { e -> HistoryRow(vm, e) }
        }
    }
}

@Composable
private fun HistoryRow(vm: AppViewModel, e: HistoryEntry) {
    var confirm by remember { mutableStateOf(false) }
    Card(Modifier
        .fillMaxWidth()
        .clickable { vm.open(e) }) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            e.input.photos.firstOrNull()?.let { Thumb(it, 72.dp) }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    e.result.name.ifBlank { "Item" },
                    fontWeight = FontWeight.Bold,
                    maxLines = 2
                )
                priceRange(e.result)?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                Text(
                    dateText(e.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { confirm = true }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete this appraisal?") },
            text = { Text("The photos and the result are removed from this phone.") },
            confirmButton = {
                TextButton(onClick = { confirm = false; vm.delete(e) }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

// ---------------------------------------------------------------- new appraisal

@Composable
fun NewScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    var camPath by rememberSaveable { mutableStateOf<String?>(null) }

    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val p = camPath
        if (ok && p != null) vm.addPhotos(listOf(Uri.fromFile(File(p))))
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(AppViewModel.MAX_PHOTOS)
    ) { uris -> vm.addPhotos(uris) }

    fun takePhoto() {
        val dir = File(ctx.cacheDir, "camera").apply { mkdirs() }
        val f = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        camPath = f.absolutePath
        camLauncher.launch(FileProvider.getUriForFile(ctx, "${ctx.packageName}.provider", f))
    }

    val canAdd = vm.photos.size < AppViewModel.MAX_PHOTOS && !vm.loading

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New appraisal") },
                navigationIcon = {
                    IconButton(onClick = { vm.screen = Screen.HOME }, enabled = !vm.loading) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Photos (${vm.photos.size}/${AppViewModel.MAX_PHOTOS})",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "Take 3 to 4 from different angles: front, back, underside and any marks or signatures.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (vm.photos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vm.photos.toList(), key = { it }) { p ->
                        Box {
                            Thumb(p, 110.dp)
                            IconButton(
                                onClick = { vm.removePhoto(p) },
                                enabled = !vm.loading,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(30.dp),
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = Color(0x99000000),
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove photo", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { takePhoto() }, enabled = canAdd, modifier = Modifier.weight(1f)) {
                    Text("Take photo")
                }
                OutlinedButton(
                    onClick = {
                        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = canAdd,
                    modifier = Modifier.weight(1f)
                ) { Text("From gallery") }
            }

            Text("Measurements", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Height cm", vm.height, { vm.height = it }, Modifier.weight(1f), number = true, enabled = !vm.loading)
                Field("Width cm", vm.width, { vm.width = it }, Modifier.weight(1f), number = true, enabled = !vm.loading)
                Field("Depth cm", vm.depth, { vm.depth = it }, Modifier.weight(1f), number = true, enabled = !vm.loading)
            }
            Field("Weight (grams)", vm.weight, { vm.weight = it }, Modifier.fillMaxWidth(), number = true, enabled = !vm.loading)
            Field("Material (bronze, oak, porcelain...)", vm.material, { vm.material = it }, Modifier.fillMaxWidth(), enabled = !vm.loading)
            Field("Marks, signature, labels", vm.markings, { vm.markings = it }, Modifier.fillMaxWidth(), lines = 2, enabled = !vm.loading)
            Field("Other notes (where found, damage, story)", vm.notes, { vm.notes = it }, Modifier.fillMaxWidth(), lines = 3, enabled = !vm.loading)

            vm.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = { vm.analyze() },
                enabled = !vm.loading && vm.photos.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) { Text("Identify and estimate price") }

            if (vm.loading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                    Text("Looking at your photos and searching the web for comparable sales. This can take up to a minute.")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------------------------------------------------------- result

@Composable
private fun Section(title: String, body: String) {
    if (body.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(body)
    }
}

@Composable
private fun Bullets(title: String, items: List<String>) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        items.forEach { Text("•  $it") }
    }
}

private fun shareText(e: HistoryEntry): String {
    val r = e.result
    return buildString {
        appendLine(r.name)
        priceRange(r)?.let { appendLine("Estimated value: $it (confidence: ${r.confidence})") }
        listOf(r.category, r.period, r.origin, r.maker, r.materials).filter { it.isNotBlank() }
            .takeIf { it.isNotEmpty() }?.let { appendLine(it.joinToString(" · ")) }
        appendLine()
        appendLine(r.description)
        if (r.priceReasoning.isNotBlank()) {
            appendLine()
            appendLine(r.priceReasoning)
        }
        appendLine()
        appendLine("AI estimate, not a certified appraisal.")
    }
}

@Composable
fun ResultScreen(vm: AppViewModel) {
    val e = vm.current ?: return
    val r = e.result
    val ctx = LocalContext.current
    val uriHandler = LocalUriHandler.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Appraisal") },
                navigationIcon = {
                    IconButton(onClick = { vm.screen = Screen.HOME }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText(e))
                        }
                        ctx.startActivity(Intent.createChooser(send, "Share appraisal"))
                    }) { Icon(Icons.Default.Share, contentDescription = "Share") }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (e.input.photos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(e.input.photos, key = { it }) { Thumb(it, 120.dp) }
                }
            }

            Text(r.name.ifBlank { "Item" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

            val meta = listOf(r.category, r.period, r.origin, r.maker).filter { it.isNotBlank() }
            if (meta.isNotEmpty()) {
                Text(meta.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            priceRange(r)?.let { range ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Estimated value", style = MaterialTheme.typography.labelLarge)
                        Text(
                            range,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (r.confidence.isNotBlank()) Text("Confidence: ${r.confidence}")
                    }
                }
            }

            Section("What it is", r.description)
            Section("Materials", r.materials)
            Section("How the price was reached", r.priceReasoning)

            if (r.comparables.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Comparables", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    r.comparables.forEach { c ->
                        val canOpen = c.url.startsWith("http")
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .let { m -> if (canOpen) m.clickable { runCatching { uriHandler.openUri(c.url) } } else m }
                        ) {
                            Text(c.title, fontWeight = FontWeight.Medium)
                            Text(
                                listOf(c.price, c.source).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (canOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Bullets("Red flags", r.redFlags)
            Bullets("Next steps", r.nextSteps)

            Text(
                "AI estimate based on your photos and web research. It is not a certified appraisal. Have valuable pieces checked by a specialist.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------------------------------------------------------- settings

@Composable
fun SettingsScreen(vm: AppViewModel) {
    var key by remember { mutableStateOf(vm.apiKey) }
    var model by remember { mutableStateOf(vm.model) }
    var currency by remember { mutableStateOf(vm.currency) }
    var show by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = { vm.screen = Screen.HOME }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "AntiqAI sends your photos and details straight from this phone to the Anthropic API, using your own key. Each appraisal is billed to your API account. The key is stored only on this phone.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text("Anthropic API key (sk-ant-...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "Hide" else "Show") } }
            )
            Text(
                "Get a key at console.anthropic.com under API keys.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Model") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = currency,
                onValueChange = { currency = it },
                label = { Text("Price currency (EUR, USD, GBP...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    vm.saveSettings(key, model, currency)
                    vm.screen = Screen.HOME
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) { Text("Save") }
        }
    }
}
