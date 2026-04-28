package com.example.docalyse


import UiScreens.AskScreen
import UiScreens.CombinedDocumentScreen
import UiScreens.PreviewScreen
import UiScreens.ScrapeScreen
import UiScreens.embeddinggetter
import UiScreens.pickScreen
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.docalyse.ui.theme.DocAlyseTheme
import dagger.hilt.android.AndroidEntryPoint
import docModels.PdfViewModel


@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()


        setContent {


            DocAlyseTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) {

                    val navController= rememberNavController()

                    NavHost(
                        navController = navController,
                        startDestination = "start"
                    ) {

                        composable("start") { backStackEntry ->

                            val parentEntry = remember(backStackEntry) {
                                navController.getBackStackEntry("start")
                            }

                            val viewModel: PdfViewModel = hiltViewModel(parentEntry)

                            pickScreen(navController, viewModel)
                        }


                        composable(
                            route = "preview/{docId}",
                            arguments = listOf(navArgument("docId") { type = NavType.LongType })
                        ) { backStackEntry ->

                            val parentEntry = remember(backStackEntry) {
                                navController.getBackStackEntry("start")
                            }

                            val viewModel: PdfViewModel = hiltViewModel(parentEntry)

                            val docId = backStackEntry.arguments!!.getLong("docId")

                            PreviewScreen(
                                docId = docId,
                                viewModel = viewModel
                            )
                        }
                        composable("scrap") {
                            ScrapeScreen(viewModel(),navController)
                        }
                        composable("combinedPreview") { backStackEntry ->

                            val parentEntry = remember(backStackEntry) {
                                navController.getBackStackEntry("start")
                            }

                            val viewModel: PdfViewModel = hiltViewModel(parentEntry)

                            CombinedDocumentScreen(navController, viewModel)
                        }
                        composable("embed") { backStackEntry ->

                            val parentEntry = remember(backStackEntry) {
                                navController.getBackStackEntry("start")
                            }

                            val viewModel: PdfViewModel = hiltViewModel(parentEntry)

                            embeddinggetter(
                                viewModel = viewModel,
                                navController = navController
                            )
                        }

                        composable("question"){
                                backStackEntry ->

                            val parentEntry = remember(backStackEntry) {
                                navController.getBackStackEntry("start")
                            }

                            val viewModel: PdfViewModel = hiltViewModel(parentEntry)

                            AskScreen(
                                viewModel = viewModel,
                                navController = navController
                            )
                        }



                    }



                }
            }
        }
    }
}

