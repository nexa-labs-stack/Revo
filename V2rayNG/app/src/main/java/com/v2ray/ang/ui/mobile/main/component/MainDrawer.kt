package com.v2ray.ang.ui.mobile.main.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.v2ray.ang.handler.AccessManager
import androidx.compose.ui.platform.LocalContext
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.RemoteConfigManager
import com.v2ray.ang.util.Utils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar

enum class MainDestination(@DrawableRes val iconRes: Int, @StringRes val labelRes: Int) {
    Subscriptions(R.drawable.ic_subscriptions_24dp, R.string.title_sub_setting),
    PerAppProxy(R.drawable.ic_per_apps_24dp, R.string.per_app_proxy_settings),
    Routing(R.drawable.ic_routing_24dp, R.string.routing_settings_title),
    UserAssets(R.drawable.ic_file_24dp, R.string.title_user_asset_setting),
    Settings(R.drawable.ic_settings_24dp, R.string.title_settings),
    Logcat(R.drawable.ic_logcat_24dp, R.string.title_logcat),
    CheckUpdate(R.drawable.ic_check_update_24dp, R.string.update_check_for_update),
    BackupRestore(R.drawable.ic_restore_24dp, R.string.title_configuration_backup_restore),
    About(R.drawable.ic_about_24dp, R.string.title_about)
}

internal val primaryDrawerItems = listOf(
    MainDestination.Subscriptions,
    MainDestination.PerAppProxy,
    MainDestination.Routing,
    MainDestination.UserAssets,
    MainDestination.Settings
)

internal val drawerItems = primaryDrawerItems + listOf(
    MainDestination.Logcat,
    MainDestination.CheckUpdate,
    MainDestination.BackupRestore,
    MainDestination.About
)

/** What a tile says under its title, in the order of the sections below. */
private fun MainDestination.subtitle(): String = when (this) {
    MainDestination.Subscriptions -> "مدیریت اشتراک‌ها"
    MainDestination.PerAppProxy -> "قوانین و کنترل برنامه‌ها"
    MainDestination.Routing -> "مسیریابی شبکه"
    MainDestination.UserAssets -> "مدیریت فایل‌های جغرافیایی"
    MainDestination.Settings -> "تنظیمات برنامه"
    MainDestination.BackupRestore -> "پشتیبان‌گیری"
    MainDestination.CheckUpdate -> "بررسی نسخه‌ی جدید"
    MainDestination.Logcat -> "گزارش‌های برنامه"
    MainDestination.About -> "نسخه و پیوندها"
}

private val drawerSections: List<Pair<String, List<MainDestination>>> = listOf(
    "مدیریت" to listOf(MainDestination.Subscriptions, MainDestination.PerAppProxy, MainDestination.Routing),
    "فایل‌ها و ابزارها" to listOf(MainDestination.UserAssets, MainDestination.Settings, MainDestination.BackupRestore),
    "سیستم" to listOfNotNull(MainDestination.CheckUpdate.takeIf { com.v2ray.ang.handler.ServerApi.enabled }, MainDestination.Logcat, MainDestination.About),
)

/** The menu: a header card, then the destinations as tiles, three to a row, under their section. */
@Composable
fun MainDrawerContent(drawerState: DrawerState, onClose: () -> Unit, onNavigate: (MainDestination) -> Unit) {
    val drawerScrollState = rememberScrollState()
    val swipeThreshold = with(LocalDensity.current) { 56.dp.toPx() }

    // The back button closes the menu first
    BackHandler(enabled = drawerState.currentValue == DrawerValue.Open) { onClose() }

    // A plain full-screen sheet (ModalDrawerSheet caps its width at 360dp, which left the menu half-open)
    Surface(
        modifier = Modifier
            .fillMaxSize()
            // A horizontal swipe in either direction closes the menu; vertical scrolling is left alone
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onHorizontalDrag = { _, delta -> total += delta },
                    onDragEnd = { if (kotlin.math.abs(total) > swipeThreshold) onClose() }
                )
            },
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(drawerScrollState)
                .verticalScrollbar(drawerScrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(role = Role.Button, onClickLabel = "بستن") { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close_24dp),
                        contentDescription = "بستن",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Full-color logo, no tint (tinting a photo logo would flatten it into a white disc)
                    Image(
                        painter = painterResource(R.drawable.ic_pattng_logo),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "تنظیمات",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val access by AccessManager.state.collectAsState()
                        if (access.name.isNotBlank()) {
                            val daysLeft = if (access.expiresMs > 0) (access.expiresMs - System.currentTimeMillis()) / 86_400_000L else -1L
                            Text(
                                text = access.name + if (daysLeft >= 0) " · $daysLeft روز مانده" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            val supportUrl = remember(drawerState.currentValue) {
                MmkvManager.decodeSettingsString(RemoteConfigManager.PREF_SUPPORT_URL).orEmpty()
            }
            val supportText = remember(drawerState.currentValue) {
                MmkvManager.decodeSettingsString(RemoteConfigManager.PREF_SUPPORT_TEXT).orEmpty().ifBlank { "پشتیبانی" }
            }
            val context = LocalContext.current
            drawerSections.forEach { (title, items) ->
                DrawerSectionTitle(title)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
                    items.forEach { item ->
                        DrawerTile(item, onNavigate, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            if (supportUrl.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(role = Role.Button) { Utils.openUri(context, supportUrl) }
                ) {
                    Text(
                        text = supportText,
                        modifier = Modifier.padding(vertical = 16.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionTitle(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

@Composable
private fun DrawerTile(item: MainDestination, onNavigate: (MainDestination) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button) { onNavigate(item) }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(item.iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = stringResource(item.labelRes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                minLines = 2
            )
            Text(
                text = item.subtitle(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
