package com.billsplitter.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.billsplitter.app.ui.BillSplitterApp
import com.billsplitter.app.ui.theme.BillSplitterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BillSplitterTheme {
                BillSplitterApp()
            }
        }
    }
}
