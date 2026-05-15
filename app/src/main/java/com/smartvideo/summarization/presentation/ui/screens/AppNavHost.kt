package com.smartvideo.summarization.presentation.ui.screens

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.smartvideo.summarization.presentation.viewmodel.MainViewModel

/** Routes used by [AppNavHost]. */
object Routes {
    const val HOME = "home"
    const val CAMERA = "camera"
    const val FACE_DB = "facedb"
}

@Composable
fun AppNavHost(viewModel: MainViewModel) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME)    { HomeScreen(viewModel, nav) }
        composable(Routes.CAMERA)  { CameraScreen(viewModel, nav) }
        composable(Routes.FACE_DB) { FaceDbScreen(viewModel, nav) }
    }
}
