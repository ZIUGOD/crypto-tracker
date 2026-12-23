package com.example.crypto_tracker.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.SectionHeader
import com.example.crypto_tracker.ui.components.groupedShape

/** Hosted legal page for [language] (the folder per language lives in [AppLanguage.legalPath]). */
internal fun legalUrl(page: String, language: AppLanguage): String =
    AppConfig.Legal.SITE_URL + language.legalPath + page

/** `"1.1 (3)"`: version name and code of the installed build. */
internal fun versionLabel(context: Context): String {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    return "${info.versionName} (${info.longVersionCode})"
}

/** Copies [version], so it can be pasted into a bug report. Android 13+ confirms by itself; older ones need the toast. */
private fun copyVersion(context: Context, version: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.project_version), version))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, R.string.project_version_copied, Toast.LENGTH_SHORT).show()
    }
}

/**
 * Last block of Settings: version, source code, legal pages and contact, then a signature line.
 * Links open outside the app; the legal pages follow the language chosen in the app.
 */
@Composable
internal fun ProjectSection(language: AppLanguage) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember(context) { versionLabel(context) }
    // A device without a browser or mail app must not crash the screen.
    val open = { url: String -> runCatching { uriHandler.openUri(url) }; Unit }

    SectionHeader(stringResource(R.string.project_title))
    CardGroup {
        val count = 5
        GroupCard(shape = groupedShape(0, count)) {
            PreferenceRow(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.project_version),
                // A long press also vibrates (combinedClickable does it); a plain tap has nothing to do.
                modifier = Modifier.combinedClickable(
                    onLongClickLabel = stringResource(R.string.project_version_copy),
                    onLongClick = { copyVersion(context, version) },
                    onClick = {}
                ),
                trailing = {
                    Text(
                        text = version,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
        }
        LinkCard(
            icon = Icons.Outlined.Code,
            title = stringResource(R.string.project_source_code),
            index = 1,
            count = count,
            onClick = { open(AppConfig.Project.SOURCE_CODE_URL) }
        )
        LinkCard(
            icon = Icons.Outlined.PrivacyTip,
            title = stringResource(R.string.privacy_policy),
            index = 2,
            count = count,
            onClick = { open(legalUrl(AppConfig.Legal.PRIVACY_PAGE, language)) }
        )
        LinkCard(
            icon = Icons.Outlined.Description,
            title = stringResource(R.string.terms_of_use),
            index = 3,
            count = count,
            onClick = { open(legalUrl(AppConfig.Legal.TERMS_PAGE, language)) }
        )
        LinkCard(
            icon = Icons.Outlined.Email,
            title = stringResource(R.string.project_contact),
            index = 4,
            count = count,
            onClick = { open("mailto:${AppConfig.Project.CONTACT_EMAIL}") }
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.project_signature),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        // Tribute to the people who matter to the author.
        Text(
            text = stringResource(R.string.project_tribute),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
    }
}

/** A card that opens a link, marked with the "opens outside" icon. */
@Composable
private fun LinkCard(icon: ImageVector, title: String, index: Int, count: Int, onClick: () -> Unit) {
    GroupCard(shape = groupedShape(index, count)) {
        PreferenceRow(
            icon = icon,
            title = title,
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
            trailing = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    }
}
