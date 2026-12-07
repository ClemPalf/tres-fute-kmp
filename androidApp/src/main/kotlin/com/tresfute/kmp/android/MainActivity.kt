package com.tresfute.kmp.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.tresfute.kmp.app.App
import com.tresfute.kmp.core.storage.AndroidStorageContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidStorageContext.initialize(this)
        enableEdgeToEdge()
        setContent {
            App()
        }
    }
}
