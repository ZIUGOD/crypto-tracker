package com.example.crypto_tracker.ui.news

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.ScreenHeader

/**
 * News Screen composable displaying recent market news headlines.
 * Currently under construction as requested.
 *
 * @param modifier Layout modifier passed from parent scaffold padding.
 */
@Composable
fun NewsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppConfig.Design.SCREEN_MARGIN_DP.dp)
            .padding(bottom = AppConfig.Design.SCREEN_MARGIN_DP.dp)
    ) {
        // Standardized Screen Header
        ScreenHeader(
            title = stringResource(R.string.news_title),
            subtitle = stringResource(R.string.news_subtitle)
        )
        Spacer(modifier = Modifier.height(16.dp))

        GroupCard {
            PreferenceRow(
                icon = Icons.Outlined.Construction,
                title = stringResource(R.string.news_under_construction_title),
                description = stringResource(R.string.news_under_construction_body)
            )
        }
    }
}
