package UiScreens

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import docModels.PdfViewModel
import vectorDatabase.DocumentChunk
import vectorDatabase.chunkText
import vectorDatabase.LlamaBridge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.*
import androidx.compose.material3.Text
import androidx.navigation.NavHostController
import vectorDatabase.copyModel
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment


@Composable
fun embeddinggetter(viewModel: PdfViewModel, navController: NavHostController) {

    val context = LocalContext.current

    val extractedText by viewModel.combinedText.collectAsState(initial = null)
    val embeddings by viewModel.embeddedChunks.collectAsState()

    LaunchedEffect(extractedText) {
        extractedText?.let {
            viewModel.createEmbeddings(context, it)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (embeddings.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(64.dp),
                    strokeWidth = 4.dp
                )

                Spacer(modifier = Modifier.height(24.dp))

                AnimatedLoadingText(text = "Generating embeddings")
            }
        } else {
            Text("Embeddings ready: ${embeddings.size} chunks")

            LaunchedEffect(Unit) {
                navController.navigate("question")
            }
        }
    }
}

@Composable
fun AnimatedLoadingText(text: String) {
    var dotCount by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            dotCount = (dotCount + 1) % 4
        }
    }

    Text(
        text = text + ".".repeat(dotCount),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
}