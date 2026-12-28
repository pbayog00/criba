package app.criba

import android.Manifest.permission.READ_MEDIA_IMAGES
import android.Manifest.permission.READ_MEDIA_VIDEO
import android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.criba.data.Decision
import app.criba.data.EventLog
import app.criba.data.Likeness
import app.criba.data.MediaItem
import app.criba.ui.CribaTheme
import app.criba.ui.DuplicatesScreen
import app.criba.ui.GroupViewer
import app.criba.ui.HomeScreen
import app.criba.ui.LogScreen
import app.criba.ui.ReviewScreen
import app.criba.ui.StatsScreen
import app.criba.ui.SwipeScreen
import app.criba.ui.Viewer
import app.criba.ui.countOf
import app.criba.ui.formatCount
import app.criba.ui.formatSize
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model: CribaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { CribaTheme { Surface(Modifier.fillMaxSize()) { Root(model) } } }
    }
}

private enum class Access { NONE, PARTIAL, FULL }

private fun Context.access(): Access {
    fun has(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    return when {
        has(READ_MEDIA_IMAGES) && has(READ_MEDIA_VIDEO) -> Access.FULL
        has(READ_MEDIA_IMAGES) || has(READ_MEDIA_VIDEO) || has(READ_MEDIA_VISUAL_USER_SELECTED) -> Access.PARTIAL
        else -> Access.NONE
    }
}

@Composable
private fun Root(model: CribaViewModel) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(context.access()) }
    var asked by rememberSaveable { mutableStateOf(false) }

    val permissions = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
        access = context.access()
        asked = true
        if (access != Access.NONE) model.refresh()
    }
    fun openSettings() = context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )
    fun ask() {
        // Tras un primer rechazo Android puede no volver a mostrar el diálogo: entonces, a los ajustes.
        if (asked) openSettings()
        else permissions.launch(arrayOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED))
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = context.access()
        EventLog.add("acceso ${access.name}")
        if (access != Access.NONE) model.refresh()
    }

    if (access == Access.NONE) Welcome(::ask) else Navigation(model, access == Access.PARTIAL, ::openSettings)
}

@Composable
private fun Welcome(onAllow: () -> Unit) {
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(32.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text("Criba", fontSize = 52.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.5).sp)
        Text(
            "Desliza a la derecha lo que quieres conservar y a la izquierda lo que sobra. " +
                "Nada se borra hasta que lo confirmes al final.",
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "La app no tiene permiso de internet, así que tus fotos no salen del móvil.",
            Modifier.padding(top = 12.dp, bottom = 32.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onAllow, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Dar acceso a mis fotos", fontSize = 17.sp)
        }
    }
}

enum class Screen { HOME, SWIPE, REVIEW, STATS, DUPLICATES, LOG }

/** Android limita cuántos elementos admite cada petición; las listas enormes van por tandas. */
private const val REMOVAL_BATCH = 1000

@Composable
fun Navigation(model: CribaViewModel, partialAccess: Boolean, onFullAccess: () -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var reviewFrom by rememberSaveable { mutableStateOf(Screen.HOME) }
    var likeness by rememberSaveable { mutableStateOf(Likeness.IDENTICAL) }
    var viewing by remember { mutableStateOf<MediaItem?>(null) }
    var batch by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var waiting by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var removed by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var stuck by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var permanent by remember { mutableStateOf(false) }
    var offerPermanent by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun goHome() {
        model.finish()
        model.closeCopies()
        screen = Screen.HOME
    }
    fun back() {
        when {
            viewing != null -> viewing = null
            // La sesión puede haberse perdido si Android cerró la app en segundo plano.
            screen == Screen.REVIEW && reviewFrom == Screen.SWIPE && model.queue.isNotEmpty() -> screen = Screen.SWIPE
            screen == Screen.REVIEW && reviewFrom == Screen.DUPLICATES -> screen = Screen.DUPLICATES
            else -> goHome()
        }
    }
    fun review() {
        reviewFrom = screen
        screen = Screen.REVIEW
    }
    fun finishRemoval() {
        val done = removed
        val failed = stuck
        batch = emptyList()
        waiting = emptyList()
        removed = emptyList()
        if (failed.isNotEmpty() && !permanent) {
            // Siguen marcadas: se ofrece la otra vía en vez de dejar la lista igual sin explicación.
            offerPermanent = failed
        }
        stuck = emptyList()
        val message = listOfNotNull(
            "${countOf(done.size, "elemento", "elementos")} ${if (permanent) "borrados" else "en la papelera"} · ${formatSize(done.sumOf { it.size })}"
                .takeIf { done.isNotEmpty() },
            "Android tampoco ha podido borrar ${formatCount(failed.size)}. Mira «Informar de un fallo» en el inicio."
                .takeIf { failed.isNotEmpty() && permanent },
        ).joinToString(". ")
        if (message.isNotEmpty()) scope.launch { snackbar.showSnackbar(message) }
        if (done.isNotEmpty() && model.records.values.none { it.decision == Decision.DISCARD }) back()
    }

    lateinit var launchBatch: () -> Unit
    val removal = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            model.onRemovalConfirmed(batch, permanent) { gone, left ->
                removed = removed + gone
                stuck = stuck + left
                if (waiting.isEmpty()) finishRemoval() else launchBatch()
            }
        } else {
            EventLog.add("borrado no permitido en el aviso de Android")
            finishRemoval()
        }
    }
    launchBatch = {
        batch = waiting.take(REMOVAL_BATCH)
        waiting = waiting.drop(REMOVAL_BATCH)
        runCatching {
            removal.launch(IntentSenderRequest.Builder(model.removalRequest(batch, permanent).intentSender).build())
        }.onFailure {
            EventLog.error("Android ha rechazado el borrado", it)
            finishRemoval()
            scope.launch { snackbar.showSnackbar("Android no ha permitido el borrado: ${it.message}") }
        }
    }
    fun remove(items: List<MediaItem>, forever: Boolean) {
        permanent = forever
        waiting = items
        launchBatch()
    }

    LaunchedEffect(screen) { EventLog.add("pantalla ${screen.name}") }

    val dark = isSystemInDarkTheme() || screen == Screen.SWIPE || viewing != null
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let {
            WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !dark
            WindowCompat.getInsetsController(it, view).isAppearanceLightNavigationBars = !dark
        }
    }
    BackHandler(enabled = screen != Screen.HOME || viewing != null) { back() }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "pantalla") { current ->
            when (current) {
                Screen.HOME -> HomeScreen(
                    library = model.library,
                    preview = model.preview,
                    pending = model.pending,
                    stats = model.stats,
                    filters = model.filters,
                    partialAccess = partialAccess,
                    onFilters = model::changeFilters,
                    onStart = { model.start(); screen = Screen.SWIPE },
                    onReview = ::review,
                    onStats = { screen = Screen.STATS },
                    onLog = { screen = Screen.LOG },
                    onDuplicates = { screen = Screen.DUPLICATES },
                    onFullAccess = onFullAccess,
                )
                Screen.SWIPE -> SwipeScreen(
                    queue = model.queue,
                    history = model.history,
                    undone = model.undone,
                    pending = model.pending,
                    onDecide = model::decide,
                    onUndo = model::undo,
                    onOpen = { viewing = it },
                    onReview = ::review,
                    onBack = ::goHome,
                    viewerOpen = viewing != null,
                )
                Screen.REVIEW -> ReviewScreen(
                    pending = model.pending,
                    busy = batch.isNotEmpty(),
                    onRescue = { item ->
                        model.rescue(item)
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            val result = snackbar.showSnackbar("Se conserva", "Deshacer", duration = SnackbarDuration.Short)
                            if (result == SnackbarResult.ActionPerformed) model.discardAgain(item)
                        }
                    },
                    onOpen = { viewing = it },
                    onTrash = { remove(model.discarded(), forever = false) },
                    onBack = ::back,
                )
                Screen.STATS -> StatsScreen(model.stats, ::back)
                Screen.LOG -> LogScreen(
                    onMessage = { message -> scope.launch { snackbar.showSnackbar(message) } },
                    onBack = ::back,
                )
                Screen.DUPLICATES -> {
                    LaunchedEffect(Unit) { model.scanCopies() }
                    DuplicatesScreen(
                        copies = model.copies,
                        progress = model.scanProgress,
                        likeness = likeness,
                        onLikeness = { likeness = it },
                        onToggle = { model.toggleCopy(likeness, it) },
                        onOpen = { viewing = it },
                        onApply = { if (model.applyChoices(likeness)) review() },
                        onBack = ::back,
                    )
                }
            }
        }
        if (offerPermanent.isNotEmpty()) {
            PermanentDialog(
                count = offerPermanent.size,
                onConfirm = {
                    // Por si mientras tanto alguna se ha conservado o ha desaparecido.
                    val still = offerPermanent.mapTo(HashSet()) { it.key }
                    offerPermanent = emptyList()
                    val items = model.discarded().filter { it.key in still }
                    if (items.isNotEmpty()) remove(items, forever = true)
                },
                onDismiss = { offerPermanent = emptyList() },
            )
        }
        viewing?.let { item ->
            if (screen == Screen.DUPLICATES) {
                val group = model.copies[likeness]?.find { group -> group.items.any { it.key == item.key } }
                if (group != null) {
                    GroupViewer(
                        group = group,
                        start = item,
                        onKeep = { model.keepCopy(likeness, it) },
                        onDiscard = { model.discardCopy(likeness, group, it) },
                        onClose = { viewing = null },
                    )
                } else {
                    // Se ha borrado desde otra app y ya no hay grupo que comparar.
                    LaunchedEffect(item) { viewing = null }
                }
            } else {
                Viewer(item) { viewing = null }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 96.dp))
    }
}

@Composable
private fun PermanentDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Android no ha podido mover ${formatCount(count)} a la papelera") },
    text = {
        Text(
            "Siguen intactos en el móvil y en esta lista. Puedes borrarlos definitivamente, " +
                "pero así no se podrán recuperar.",
        )
    },
    confirmButton = { TextButton(onClick = onConfirm) { Text("Borrar para siempre", color = MaterialTheme.colorScheme.error) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Dejarlos") } },
)
