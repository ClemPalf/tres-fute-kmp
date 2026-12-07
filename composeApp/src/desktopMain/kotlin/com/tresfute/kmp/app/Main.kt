package com.tresfute.kmp.app

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

public fun main() {
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Très Futé — Paper Companion",
            state = rememberWindowState(width = 1200.dp, height = 860.dp),
        ) {
            App()
        }
    }
}
