package app.criba.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.criba.data.EventLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val NEW_ISSUE = "https://github.com/pbayog00/criba/issues/new"

/** Enseña el registro tal cual se exporta, para que se vea qué lleva antes de compartirlo. */
@Composable
fun LogScreen(onMessage: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { text = withContext(Dispatchers.IO) { EventLog.text() } }

    val save = rememberLauncherForActivityResult(CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                }.onFailure { EventLog.error("no se ha podido exportar el registro", it) }.isSuccess
            }
            onMessage(if (saved) "Registro guardado" else "No se ha podido guardar")
        }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp)) {
        ScreenHeader("Registro", onBack)
        Text(
            "Ayuda a encontrar un fallo. No lleva fotos, nombres, álbumes, rutas ni fechas, y no se envía solo. " +
                "Guárdalo y adjúntalo tú al informar del fallo.",
            Modifier.padding(top = 4.dp, bottom = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            val lines = remember(text) { text.trimEnd().lines() }
            LazyColumn(Modifier.padding(16.dp)) {
                items(lines) { Text(it, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { save.launch("criba-registro.txt") },
                enabled = text.isNotEmpty(),
                modifier = Modifier.weight(1f).height(56.dp),
            ) { Text("Guardar") }
            OutlinedButton(
                onClick = {
                    // Lo abre el navegador: Criba no se conecta a nada.
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NEW_ISSUE)))
                    } catch (_: ActivityNotFoundException) {
                        onMessage("No hay ningún navegador para abrir GitHub")
                    }
                },
                modifier = Modifier.weight(1f).height(56.dp),
            ) { Text("Abrir un issue") }
        }
        TextButton(
            onClick = {
                scope.launch {
                    text = withContext(Dispatchers.IO) {
                        EventLog.clear()
                        EventLog.text()
                    }
                }
            },
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
        ) { Text("Vaciar registro") }
    }
}
