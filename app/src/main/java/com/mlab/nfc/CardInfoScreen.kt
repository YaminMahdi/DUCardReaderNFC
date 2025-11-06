package com.mlab.nfc

import android.R.attr.fontFamily
import android.R.attr.fontWeight
import android.R.attr.text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
fun CardInfoScreen(
    cardInfo: CardInfo?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (cardInfo == null) {
            NoCardDetected()
        } else {
            CardInfoHeader(cardInfo)
            CardDetails(cardInfo)
            ApplicationsList(cardInfo.applications)
        }
    }
}

@Composable
private fun NoCardDetected() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.CreditCard,
            contentDescription = "No Card",
            modifier = Modifier.size(120.dp),
            tint = MaterialTheme.colorScheme.outline
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No Card Detected",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Tap your card to the back of the device",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CardInfoHeader(cardInfo: CardInfo) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Profile Icon with background
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(.5f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Profile",
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }

            // Name or UID as fallback
            val displayName = cardInfo.data?.name ?: "Smart Card"
            Text(
                text = displayName.toTitleCase(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // UID
            Text(
                text = "Student ID: ${cardInfo.data?.duId}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun CardDetails(cardInfo: CardInfo) {
    val cardData = cardInfo.data

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Card Details",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // UUID Number
            cardData?.uid?.let { duId ->
                InfoRow(
                    icon = Icons.Rounded.Numbers,
                    label = "Card UID",
                    value = duId,
                    fontFamily = FontFamily.Monospace
                )
            }

            // DU ID Number
            cardData?.duId?.let { duId ->
                InfoRow(
                    icon = Icons.Rounded.Fingerprint,
                    label = "DU ID Number",
                    value = duId.toString(),
                    isImportant = true
                )
            }

            // Date
            cardData?.date?.let { date ->
                InfoRow(
                    icon = Icons.Rounded.CalendarToday,
                    label = "Expiry Date",
                    value = date
                )
            }

            // Name (already shown in header, but can show here if needed)
            cardData?.name?.let { name ->
                InfoRow(
                    icon = Icons.Rounded.Badge,
                    label = "Full Name",
                    value = name.toTitleCase()
                )
            }
        }
    }
}

@Composable
private fun ApplicationsList(applications: List<CardInfo.Application>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Applications (${applications.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(applications) { app ->
                    ApplicationItem(app)
                }
            }
        }
    }
}

@Composable
private fun ApplicationItem(app: CardInfo.Application) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = "Application",
                modifier = Modifier.size(20.dp)
            )

            Text(
                text = app.aid.toHex(),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            )

            Text(
                text = if(app.isDecrypted) "(Decrypted)" else "(Encrypted)",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                color = if(app.isDecrypted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )

            Spacer(modifier = Modifier.weight(1f))

            // Show application type based on common AIDs
            val appType = when (app.aid.toHex()) {
                "0C0000" -> "Main Data"
                "070000" -> "System"
                "100000" -> "Backup"
                "040000" -> "Config"
                else -> "Application"
            }
            Text(
                text = appType,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    isImportant: Boolean = false,
    fontFamily: FontFamily? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = if (isImportant) {
                    MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                color = if (isImportant) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                fontFamily = fontFamily
            )
        }
    }
}

// Extension function to convert ByteArray to hex string
private fun ByteArray.toHex(): String = joinToString("") { "%02X".format(it) }

private fun String.toTitleCase(): String =
    lowercase().split(" ").joinToString(" ") { word ->
        word.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase() else it.toString()
        }
    }

// Preview
@Preview(showBackground = true)
@Composable
fun CardInfoScreenPreview() {
    MaterialTheme {
        CardInfoScreen(
            cardInfo = CardInfo(
                applications = listOf(
                    CardInfo.Application(
                        aid = byteArrayOf(0x0C, 0x00, 0x00),
                        isDecrypted = true
                    )
                ),
                data = CardData(
                    uid = "0653565606123",
                    date = "31-SEPT-2023",
                    duId = 2019724459L,
                    name = "AHMAD UMAR MAHDI"
                )
            )
        )
    }
}

@Preview(showBackground = true)
@Composable
fun NoCardPreview() {
    MaterialTheme {
        CardInfoScreen(cardInfo = null)
    }
}