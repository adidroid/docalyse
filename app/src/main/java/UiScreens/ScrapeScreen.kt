package UiScreens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import webScraping.ScrapeViewModel


@Composable
fun ScrapeScreen(viewModel: ScrapeViewModel = viewModel(),navController: NavHostController) {
    val titles = viewModel.titles

    LazyColumn {
        items(titles) {
            Text(text = it)
        }
    }
}


