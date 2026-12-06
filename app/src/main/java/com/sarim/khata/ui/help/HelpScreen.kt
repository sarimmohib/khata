package com.sarim.khata.ui.help

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.BuildConfig
import com.sarim.khata.ui.components.MonoLabel
import com.sarim.khata.ui.components.ScreenHeader
import com.sarim.khata.ui.components.leafBlock
import com.sarim.khata.ui.theme.Palette

/** How the app works, in plain words. */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "How it works",
            meta = "THE WHOLE MODEL ON ONE PAGE",
            actionLabel = "BACK",
            onAction = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Block("The one rule", Palette.Gave) {
                    Text(
                        "Every movement of money is its own entry. Nothing is ever marked paid.",
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = Palette.Ink,
                    )
                }
            }

            item {
                Block("The two directions", Palette.Gave) {
                    DirectionLine(
                        gave = true,
                        title = "I gave",
                        body = "You handed them money. They owe you. Shown in green.",
                    )
                    Spacer(Modifier.height(12.dp))
                    DirectionLine(
                        gave = false,
                        title = "I took",
                        body = "You received money from them. You owe them. Shown in red.",
                    )
                }
            }

            item {
                Block("Repaying", Palette.Violet) {
                    Text(
                        "Give someone 300 and they owe 300. When they pay it back, add 300 with status \"I took\". " +
                            "The balance returns to zero, and the original entry is never touched — a second entry sits beside it.",
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = Palette.Ink,
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Palette.Accents[2])
                            .padding(16.dp),
                    ) {
                        AmountLine("You give", "I gave", "300.00", Palette.Gave)
                        Spacer(Modifier.height(8.dp))
                        AmountLine("They pay back", "I took", "300.00", Palette.Owed)
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Faint.copy(alpha = 0.4f)))
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MonoLabel("BALANCE", color = Palette.Muted, size = 8)
                            Text("Settled", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Palette.Settled)
                        }
                    }
                }
            }

            item {
                Block("Things, not money", Palette.Teal) {
                    Text(
                        "Owe stuff tracks what you lent or borrowed: a drill, a charger, a book. " +
                            "It is kept apart from money because a thing comes back as itself, not as a repayment.",
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = Palette.Ink,
                    )
                }
            }

            item {
                Block("Colour", Palette.Blue) {
                    Text(
                        "Green means money coming to you, red means money you owe. " +
                            "Every amount also carries an arrow and a sign, so colour is never the only thing telling you which way it went.",
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = Palette.Ink,
                    )
                }
            }

            item {
                Block("Backups", Palette.Amber) {
                    Text(
                        "Khata reads and writes the JSON format the older khata app used, so a file from either app opens in the other. " +
                            "That format stored repayments in a list on the original entry; on import each becomes a real entry in the opposite direction, so the balance is unchanged.",
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = Palette.Ink,
                    )
                }
            }

            item {
                Block("Privacy", Palette.Faint) {
                    Text(
                        "There is no internet permission. No analytics, no ads, no account. " +
                            "The book stays on this device unless you export it yourself.",
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = Palette.Ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun Block(title: String, spine: androidx.compose.ui.graphics.Color, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .leafBlock(Palette.Accents[2], spine, radius = 24.dp, tight = 6.dp, strength = 1.2f)
            .padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 18.dp),
    ) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Palette.Ink)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun DirectionLine(gave: Boolean, title: String, body: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (gave) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
            contentDescription = null,
            tint = if (gave) Palette.Gave else Palette.Owed,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (gave) Palette.Gave else Palette.Owed)
            Text(body, fontSize = 13.sp, lineHeight = 19.sp, color = Palette.Muted)
        }
    }
}

@Composable
private fun AmountLine(label: String, status: String, amount: String, tint: androidx.compose.ui.graphics.Color) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(label, fontSize = 14.sp, color = Palette.Ink)
            MonoLabel(status.uppercase(), color = tint, size = 8)
        }
        Text("Rs $amount", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = tint)
    }
}

/** Version, licence and what the app is. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.Bone)) {
        ScreenHeader(
            title = "About",
            meta = "VERSION ${BuildConfig.VERSION_NAME}",
            actionLabel = "BACK",
            onAction = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .leafBlock(MaterialTheme.colorScheme.primaryContainer, Palette.Gave, strength = 1.6f)
                        .padding(start = 24.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
                ) {
                    Text("Khata", fontSize = 24.sp, color = Palette.Ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "A ledger for the people you lend to, and borrow from.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = Palette.Muted,
                    )
                }
            }

            item {
                Block("Details", Palette.Faint) {
                    InfoLine("Version", BuildConfig.VERSION_NAME)
                    InfoLine("Build", BuildConfig.BUILD_TYPE)
                    InfoLine("Package", BuildConfig.APPLICATION_ID)
                    InfoLine("Design system", "Ledger")
                    InfoLine("Licence", "MIT")
                }
            }

            item {
                Block("What it does not do", Palette.Faint) {
                    Text(
                        "It does not use the internet, show ads, collect analytics, or need an account. " +
                            "Everything it shows comes from what you put in it.",
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = Palette.Ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 14.sp, color = Palette.Muted)
        Text(value, fontSize = 14.sp, color = Palette.Ink)
    }
}
