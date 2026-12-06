package com.sarim.khata.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.BuildConfig
import com.sarim.khata.ui.components.MonoButton
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/**
 * Where a new version comes from.
 *
 * Khata has no internet permission, so it cannot fetch a release itself. This screen
 * says so plainly and hands the user to the browser, where they download the APK and
 * install it. That keeps the app's promise intact: nothing on the device reaches the
 * network on its own.
 */
@Composable
fun UpdateScreen(
    onBack: () -> Unit,
    onOpenReleases: () -> Unit,
    canInstall: Boolean,
    onOpenInstallSettings: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "Updates",
            meta = "YOU ARE ON ${BuildConfig.VERSION_NAME}",
            actionLabel = "BACK",
            onAction = onBack,
        )

        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .leafBlock(MaterialTheme.colorScheme.primaryContainer, Palette.Gave, strength = 1.6f)
                    .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
            ) {
                MonoLabel("CURRENT VERSION", color = Palette.Muted, size = 8)
                Spacer(Modifier.height(4.dp))
                Text(BuildConfig.VERSION_NAME, fontSize = 24.sp, color = Palette.Ink)
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .leafBlock(Palette.Accents[2], Palette.Blue)
                .padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 18.dp),
        ) {
            Text("How updating works", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
            Spacer(Modifier.height(10.dp))
            Text(
                "Khata has no internet permission, so it cannot check for or download an update on its own. " +
                    "That is deliberate — nothing on this device can reach the network without you.",
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = Palette.Ink,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "To update, open the releases page below, download the latest APK, and open it. " +
                    "Android will ask you to confirm.",
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = Palette.Muted,
            )
            Spacer(Modifier.height(16.dp))
            MonoButton("Open the releases page", onOpenReleases, filled = true, modifier = Modifier.fillMaxWidth())
        }

        if (!canInstall) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .leafBlock(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error)
                    .padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 18.dp),
            ) {
                Text("One permission needed", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Android needs your permission before Khata can install an update it was handed. " +
                        "Grant it once and it will not ask again.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = Palette.Muted,
                )
                Spacer(Modifier.height(14.dp))
                MonoButton("Grant it", onOpenInstallSettings, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
