package com.skocur.photos

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import kotlin.system.exitProcess
import com.skocur.photos.ui.AppScreen
import com.skocur.photos.ui.theme.PhotosTheme

fun main() = application {
    Window(onCloseRequest = ::closeApp, title = "Google Photos Metadata Merger") {
        PhotosTheme {
            Surface(modifier = Modifier.fillMaxSize()) {
                AppScreen()
            }
        }
    }
}

private fun closeApp() {
    exitProcess(0)
}
