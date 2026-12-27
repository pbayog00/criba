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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import app.criba.data.MediaItem
import app.criba.ui.CribaTheme
import app.criba.ui.HomeScreen
import app.criba.ui.ReviewScreen
import app.criba.ui.StatsScreen
import app.criba.ui.SwipeScreen
import app.criba.ui.Viewer
import app.criba.ui.countOf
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

enum class Screen { HOME, SWIPE, REVIEW, STATS }

/** Android limita cuántos elementos admite cada petición; las listas enormes van por tandas. */
private const val BATCH = 1000

@Composable
fun Navigation(model: CribaViewModel, partialAccess: Boolean, onFullAccess: () -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var reviewFrom by rememberSaveable { mutableStateOf(Screen.HOME) }
    var viewing by remember { mutableStateOf<MediaItem?>(null) }
    var batch by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var waiting by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var trashed by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun goHome() {
        model.finish()
        screen = Screen.HOME
    }
    fun back() {
        when {
            viewing != null -> viewing = null
            // La sesión puede haberse perdido si Android cerró la app en segundo plano.
            screen == Screen.REVIEW && reviewFrom == Screen.SWIPE && model.queue.isNotEmpty() -> screen = Screen.SWIPE
            else -> goHome()
        }
    }
    fun review() {
        reviewFrom = screen
        screen = Screen.REVIEW
    }
    fun finishTrash() {
        val done = trashed
        batch = emptyList()
        waiting = emptyList()
        trashed = emptyList()
        if (done.isEmpty()) return
        scope.launch {
            snackbar.showSnackbar(
                "${countOf(done.size, "elemento", "elementos")} en la papelera · ${formatSize(done.sumOf { it.size })}",
            )
        }
        if (model.records.values.none { it.decision == Decision.DISCARD }) back()
    }

    lateinit var launchBatch: () -> Unit
    val trash = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            model.onTrashConfirmed(batch) { gone ->
                trashed = trashed + gone
                if (waiting.isEmpty()) finishTrash() else launchBatch()
            }
        } else {
            finishTrash()
        }
    }
    launchBatch = {
        batch = waiting.take(BATCH)
        waiting = waiting.drop(BATCH)
        runCatching { trash.launch(IntentSenderRequest.Builder(model.trashRequest(batch).intentSender).build()) }
            .onFailure {
                finishTrash()
                scope.launch { snackbar.showSnackbar("Android no ha permitido el borrado: ${it.message}") }
            }
    }

    // Las favoritas se marcan juntas al volver al inicio: así no se interrumpe el deslizar y deshacer es inmediato.
    var favoriting by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var favoritesFailed by remember { mutableStateOf(false) }
    val favorite = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        val items = favoriting
        favoriting = emptyList()
        if (result.resultCode == Activity.RESULT_OK) {
            model.onFavoritesConfirmed(items) { marked ->
                scope.launch {
                    snackbar.showSnackbar(
                        if (marked == items.size) countOf(marked, "marcada como favorita", "marcadas como favoritas")
                        else "Android solo ha marcado $marked de ${items.size} como favoritas",
                    )
                }
            }
        } else {
            favoritesFailed = true
        }
    }
    LaunchedEffect(screen, model.library) {
        if (screen != Screen.HOME || favoriting.isNotEmpty() || favoritesFailed) return@LaunchedEffect
        val items = model.toFavorite().take(BATCH)
        if (items.isEmpty()) return@LaunchedEffect
        favoriting = items
        runCatching { favorite.launch(IntentSenderRequest.Builder(model.favoriteRequest(items).intentSender).build()) }
            .onFailure {
                favoriting = emptyList()
                favoritesFailed = true
                snackbar.showSnackbar("No se han podido marcar las favoritas: ${it.message}")
            }
    }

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
                    onStart = { favoritesFailed = false; model.start(); screen = Screen.SWIPE },
                    onReview = ::review,
                    onStats = { screen = Screen.STATS },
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
                    onTrash = { waiting = model.discarded(); launchBatch() },
                    onBack = ::back,
                )
                Screen.STATS -> StatsScreen(model.stats, ::back)
            }
        }
        viewing?.let { Viewer(it) { viewing = null } }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 96.dp))
    }
}
