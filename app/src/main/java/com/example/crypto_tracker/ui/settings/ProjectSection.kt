package com.example.crypto_tracker.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AdsClick
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StarRate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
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
import com.example.crypto_tracker.ui.components.isAppDark
import com.example.crypto_tracker.ui.components.openInApp
import com.example.crypto_tracker.update.VersionStatus
import com.example.crypto_tracker.update.openStorePage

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
 * Last block of Settings: how the app works, legal pages, source code, licenses, rating, contact and version, then a signature line.
 * Where the law gives the user a choice about ads, [onChangeAdChoice] adds a card to change it.
 * Every page opens in a window over the app; only email and the Play Store need another app.
 */
@Composable
internal fun ProjectSection(
    language: AppLanguage,
    versionStatus: VersionStatus,
    onShowWelcome: () -> Unit,
    onRate: () -> Unit,
    onChangeAdChoice: (() -> Unit)?
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val dark = isAppDark()
    val pages = listOf(
        ProjectPage(Icons.Outlined.Description, R.string.terms_of_use, legalUrl(AppConfig.Legal.TERMS_PAGE, language)),
        ProjectPage(Icons.Outlined.PrivacyTip, R.string.privacy_policy, legalUrl(AppConfig.Legal.PRIVACY_PAGE, language)),
        ProjectPage(Icons.Outlined.Code, R.string.project_source_code, AppConfig.Project.SOURCE_CODE_URL),
        ProjectPage(Icons.Outlined.Balance, R.string.project_licenses, legalUrl(AppConfig.Legal.LICENSES_PAGE, language)),
        ProjectPage(Icons.Outlined.QueryStats, R.string.powered_by_coingecko, AppConfig.Network.COINGECKO_API_PAGE_URL)
    )
    val count = pages.size + if (onChangeAdChoice != null) 5 else 4

    SectionHeader(stringResource(R.string.project_title))
    CardGroup {
        LinkCard(
            icon = Icons.AutoMirrored.Outlined.HelpOutline,
            title = stringResource(R.string.welcome_reopen),
            trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            shape = groupedShape(0, count),
            onClick = onShowWelcome
        )
        pages.forEachIndexed { index, page ->
            LinkCard(
                icon = page.icon,
                title = stringResource(page.title),
                trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                shape = groupedShape(index + 1, count),
                onClick = { openInApp(context, page.url, dark) }
            )
        }
        if (onChangeAdChoice != null) {
            LinkCard(
                icon = Icons.Outlined.AdsClick,
                title = stringResource(R.string.ad_choices),
                trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                shape = groupedShape(pages.size + 1, count),
                onClick = onChangeAdChoice
            )
        }
        LinkCard(
            icon = Icons.Outlined.StarRate,
            title = stringResource(R.string.project_rate),
            trailingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
            shape = groupedShape(count - 3, count),
            onClick = onRate
        )
        LinkCard(
            icon = Icons.Outlined.Email,
            title = stringResource(R.string.project_contact),
            trailingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
            shape = groupedShape(count - 2, count),
            onClick = {
                try {
                    uriHandler.openUri("mailto:${AppConfig.Project.CONTACT_EMAIL}")
                } catch (_: IllegalArgumentException) {
                    // No mail app installed: nothing to open.
                }
            }
        )
        VersionCard(status = versionStatus, shape = groupedShape(count - 1, count))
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

private class ProjectPage(val icon: ImageVector, @param:StringRes val title: Int, val url: String)

/** Installed version and whether it is the newest. Tapping it only does something when there is an update. */
@Composable
private fun VersionCard(status: VersionStatus, shape: Shape) {
    val context = LocalContext.current
    val version = remember(context) { versionLabel(context) }
    val hasUpdate = status == VersionStatus.UPDATE_AVAILABLE
    GroupCard(shape = shape) {
        PreferenceRow(
            icon = Icons.Outlined.Info,
            title = stringResource(R.string.project_version),
            description = when (status) {
                VersionStatus.UNKNOWN -> null
                VersionStatus.UP_TO_DATE -> stringResource(R.string.project_version_up_to_date)
                VersionStatus.UPDATE_AVAILABLE -> stringResource(R.string.project_version_update)
            },
            // A long press also vibrates (combinedClickable does it).
            modifier = Modifier.combinedClickable(
                onLongClickLabel = stringResource(R.string.project_version_copy),
                onLongClick = { copyVersion(context, version) },
                onClickLabel = if (hasUpdate) stringResource(R.string.project_version_open_store) else null,
                onClick = { if (hasUpdate) openStorePage(context) }
            ),
            trailing = {
                Text(
                    text = version,
                    style = MaterialTheme.typography.bodyMedium,
                    color = with(MaterialTheme.colorScheme) { if (hasUpdate) primary else onSurfaceVariant }
                )
            }
        )
    }
}

/** First thing in Settings, where the tour says it is: the answers for people who are new to crypto. */
@Composable
internal fun StartHereCard(onClick: () -> Unit, shape: Shape) {
    LinkCard(
        icon = Icons.Outlined.School,
        title = stringResource(R.string.start_here_title),
        description = stringResource(R.string.start_here_description),
        trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        shape = shape,
        onClick = onClick
    )
}

/** A card that opens something: [trailingIcon] tells whether it stays in the app or goes to another one. */
@Composable
private fun LinkCard(
    icon: ImageVector,
    title: String,
    trailingIcon: ImageVector,
    shape: Shape,
    onClick: () -> Unit,
    description: String? = null
) {
    GroupCard(shape = shape) {
        PreferenceRow(
            icon = icon,
            title = title,
            description = description,
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
            trailing = {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    }
}
