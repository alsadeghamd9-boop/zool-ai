/*
zool-ai — Arabic-first AI chat + Hugging Face browser.
Based on OpenDroidChat (Copyright (C) 2025-2026 HOE Team, MIT License).
*/
package com.kgsoft.zoolai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kgsoft.zoolai.data.ThemeMode
import com.kgsoft.zoolai.ui.BrowserScreen
import com.kgsoft.zoolai.ui.ChatScreen
import com.kgsoft.zoolai.ui.ChatViewModel
import com.kgsoft.zoolai.ui.SettingsScreen
import com.kgsoft.zoolai.ui.theme.ZoolTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ChatViewModel = viewModel(factory = ChatViewModel.factory(application))
            ZoolApp(vm)
        }
    }
}

@Composable
private fun ZoolApp(vm: ChatViewModel) {
    // Arabic first: the whole UI is always laid out right-to-left.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val settings by vm.settings.collectAsState()
        val darkTheme = when (settings.theme) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }

        ZoolTheme(darkTheme = darkTheme) {
            var tab by rememberSaveable { mutableIntStateOf(TAB_CHAT) }

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(
                            selected = tab == TAB_CHAT,
                            onClick = { tab = TAB_CHAT },
                            icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
                            label = { Text("المحادثة") }
                        )
                        NavigationBarItem(
                            selected = tab == TAB_BROWSER,
                            onClick = { tab = TAB_BROWSER },
                            icon = { Icon(Icons.Default.Language, contentDescription = null) },
                            label = { Text("متصفح Hugging Face") }
                        )
                        NavigationBarItem(
                            selected = tab == TAB_SETTINGS,
                            onClick = { tab = TAB_SETTINGS },
                            icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            label = { Text("الإعدادات") }
                        )
                    }
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .imePadding()
                ) {
                    when (tab) {
                        TAB_CHAT -> ChatScreen(vm = vm, onOpenSettings = { tab = TAB_SETTINGS })
                        TAB_BROWSER -> BrowserScreen()
                        else -> SettingsScreen(vm = vm)
                    }
                }
            }
        }
    }
}

private const val TAB_CHAT = 0
private const val TAB_BROWSER = 1
private const val TAB_SETTINGS = 2
