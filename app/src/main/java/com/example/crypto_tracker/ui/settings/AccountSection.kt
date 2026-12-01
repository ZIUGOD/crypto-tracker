package com.example.crypto_tracker.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.SectionHeader

/** Account block: profile + sign out when signed in, consent + Google sign-in otherwise. */
@Composable
internal fun AccountSection(
    account: AccountState,
    privacyAccepted: Boolean,
    isSigningIn: Boolean,
    canSignIn: Boolean,
    onPrivacyAcceptedChange: (Boolean) -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    SectionHeader(stringResource(R.string.account_title))

    when (account) {
        is AccountState.SignedIn -> {
            SignedInCard(account, onSignOut)
            LegalLinks()
        }
        AccountState.SignedOut -> SignedOutCard(
            privacyAccepted = privacyAccepted,
            isSigningIn = isSigningIn,
            canSignIn = canSignIn,
            onPrivacyAcceptedChange = onPrivacyAcceptedChange,
            onSignIn = onSignIn
        )
    }
}

@Composable
private fun SignedInCard(account: AccountState.SignedIn, onSignOut: () -> Unit) {
    GroupCard {
        PreferenceRow(
            icon = Icons.Outlined.AccountCircle,
            title = account.displayName,
            description = account.email
        )
    }
    Spacer(modifier = Modifier.height(12.dp))

    Button(
        onClick = onSignOut,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text = stringResource(R.string.account_sign_out))
    }
}

@Composable
private fun SignedOutCard(
    privacyAccepted: Boolean,
    isSigningIn: Boolean,
    canSignIn: Boolean,
    onPrivacyAcceptedChange: (Boolean) -> Unit,
    onSignIn: () -> Unit
) {
    GroupCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GoogleLogo(size = 24)
                Text(
                    text = stringResource(R.string.account_sign_in_google),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = stringResource(R.string.account_sync_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            PrivacyConsent(
                accepted = privacyAccepted,
                onAcceptedChange = onPrivacyAcceptedChange
            )

            Button(
                onClick = onSignIn,
                modifier = Modifier.fillMaxWidth(),
                enabled = canSignIn
            ) {
                GoogleLogo(size = 20)
                Spacer(modifier = Modifier.width(10.dp))
                Text(text = stringResource(if (isSigningIn) R.string.account_signing_in else R.string.account_sign_in_google))
            }
        }
    }
}

@Composable
private fun PrivacyConsent(accepted: Boolean, onAcceptedChange: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.privacy_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.privacy_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LegalLinks()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = accepted, onValueChange = onAcceptedChange, role = Role.Checkbox)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Checkbox(checked = accepted, onCheckedChange = null)
                Text(
                    text = stringResource(R.string.privacy_accept),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** Text links to the hosted Privacy Policy and Terms of Use (URLs in [AppConfig.Legal]). */
@Composable
private fun LegalLinks() {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        TextButton(onClick = { uriHandler.openUri(AppConfig.Legal.PRIVACY_POLICY_URL) }) {
            Text(stringResource(R.string.privacy_policy))
        }
        TextButton(onClick = { uriHandler.openUri(AppConfig.Legal.TERMS_OF_USE_URL) }) {
            Text(stringResource(R.string.terms_of_use))
        }
    }
}

@Composable
private fun GoogleLogo(size: Int) {
    Image(
        painter = painterResource(id = R.drawable.ic_google_logo),
        contentDescription = stringResource(R.string.account_google_logo),
        modifier = Modifier.size(size.dp)
    )
}
