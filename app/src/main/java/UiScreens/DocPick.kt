package UiScreens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import docModels.PdfViewModel
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import docModels.openDocument


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun pickScreen(navController: NavHostController, viewModel: PdfViewModel)
{         val context = LocalContext.current

    val selectedDocs by viewModel.selectedDocs.collectAsState()
    val combinedText by viewModel.combinedText.collectAsState()
    val navigateToCombined by viewModel.navigateToCombined.collectAsState()



    val documentPickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            uri?.let {
                viewModel.handleDocument(uri, context)
            }
        }


    val DocumentList by viewModel.documents.collectAsState()




    LazyColumn (modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment =
            Alignment.CenterHorizontally){

        item{
            Button(onClick = {

            documentPickerLauncher.launch(arrayOf("*/*"
                   ))
        }) {
            Text("Upload Document")
        }
        }


        item(){Spacer(modifier= Modifier.height(12.dp))}
        items(items = DocumentList) { doc ->

            Card(
                modifier = Modifier
                    .combinedClickable(
                        onClick = {
                            if (selectedDocs.isNotEmpty()) {
                                viewModel.toggleSelection(doc.id)
                            } else {
                                navController.navigate("preview/${doc.id}")
                            }
                        },
                        onLongClick = {
                            viewModel.toggleSelection(doc.id)
                        }
                    )
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor =
                        if (selectedDocs.contains(doc.id))
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.surface
                )
            )



            {Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${doc.fileName} (${doc.extension.uppercase()})"
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row {
                    FloatingActionButton(
                        onClick = { viewModel.deleteDocument(doc) },
                        modifier=Modifier.weight(2f)
                    ) {
                        Icon(Icons.Filled.Delete, "Floating action button")
                    }
                        Spacer(modifier = Modifier.weight(1f))
                    FloatingActionButton(
                        onClick = {
                            openDocument(
                                context = context,
                                filePath = doc.filePath,
                                mimeType = doc.mimeType
                            )
                        },   modifier=Modifier.weight(2f)

                    ) {
                        Icon(Icons.Filled.Info, "Floating action button")
                    }
                }
                }
                    Spacer(modifier = Modifier.height(12.dp))
                }



            }

        item{if (selectedDocs.isNotEmpty()) {
            Button(
                onClick = {
                    viewModel.extractMultipleDocuments()


                }
            ) {
                Text("Extract ${selectedDocs.size} Documents")
            }
        }}
        item{}
        }

    LaunchedEffect(navigateToCombined) {
        if (navigateToCombined) {
            navController.navigate("combinedPreview")
            viewModel.onNavigatedToCombined()
        }
    }

}





