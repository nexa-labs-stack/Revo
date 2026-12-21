package com.v2ray.ang.ui.mobile

import android.content.Intent
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.ui.TranslatorsActivity
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.NavigationBarsSpacer
import com.v2ray.ang.ui.mobile.compose.SettingsMenuItem
import com.v2ray.ang.ui.mobile.compose.VersionInfoBlock
import com.v2ray.ang.vm.AboutViewModel

class AboutActivity : BaseComponentActivity() {

    private val viewModel: AboutViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    @Composable
    override fun ScreenContent() {
        AboutScreen(
            viewModel = viewModel,
            onBackClick = { finish() },
            onTranslatorsClick = {
                startActivity(Intent(this, TranslatorsActivity::class.java))
            }
        )
    }
}

@Composable
fun AboutScreen(
    viewModel: AboutViewModel,
    onBackClick: () -> Unit,
    onTranslatorsClick: () -> Unit
) {
    val context = LocalContext.current

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AppTopBar(
                title = stringResource(R.string.title_about),
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // Revo: our own links only; the sources used and their licenses are credited in the repository.
            if (AppConfig.SOURCE_CODE_URL.isNotBlank()) {
                SettingsMenuItem(
                    icon = painterResource(R.drawable.ic_github_24dp),
                    title = "GitHub",
                    subtitle = stringResource(R.string.title_source_code),
                    onClick = { viewModel.openSourceCodeUrl(context) }
                )
            }
            if (AppConfig.TELEGRAM_URL.isNotBlank()) {
                SettingsMenuItem(
                    icon = painterResource(R.drawable.ic_telegram_24dp),
                    title = "تلگرام",
                    onClick = { viewModel.openTelegramUrl(context) }
                )
            }
            VersionInfoBlock(
                versionText = viewModel.versionText,
                appIdText = viewModel.appIdText
            )
            NavigationBarsSpacer()
        }
    }
}
