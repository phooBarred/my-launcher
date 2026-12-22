/*
 * Copyright 2022, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.mylauncher.ui.preferences.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import com.mylauncher.ui.preferences.LocalIsExpandedScreen
import com.mylauncher.ui.preferences.components.NavigationActionPreference
import com.mylauncher.ui.preferences.components.layout.PreferenceGroup
import com.mylauncher.ui.preferences.components.layout.PreferenceLayout
import com.mylauncher.ui.preferences.components.layout.PreferenceTemplate
import com.mylauncher.ui.preferences.navigation.AboutLicenses

private const val PROJECT_URL = "https://github.com/phooBarred/my-launcher"

@Composable
fun About(modifier: Modifier = Modifier) {
    PreferenceLayout(
        label = stringResource(R.string.about_label),
        modifier = modifier,
        backArrowVisible = !LocalIsExpandedScreen.current,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.my_launcher_mark),
            contentDescription = null,
            modifier = Modifier
                .padding(top = 16.dp, bottom = 4.dp)
                .size(72.dp)
                .clip(CircleShape)
                .background(colorResource(R.color.my_launcher_sky)),
        )
        Text(
            text = stringResource(R.string.derived_app_name),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.my_about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        PreferenceGroup {
            ProjectLink(
                label = stringResource(R.string.my_source_code),
                icon = R.drawable.ic_github,
                url = PROJECT_URL,
            )
            ProjectLink(
                label = stringResource(R.string.my_releases),
                icon = R.drawable.ic_new_releases,
                url = "$PROJECT_URL/releases",
            )
        }
        PreferenceGroup {
            NavigationActionPreference(
                label = stringResource(R.string.acknowledgements),
                destination = AboutLicenses,
            )
        }
    }
}

@Composable
private fun ProjectLink(label: String, icon: Int, url: String) {
    val context = LocalContext.current
    PreferenceTemplate(
        title = { Text(label) },
        startWidget = {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        modifier = Modifier.clickable {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.my_link_unavailable, Toast.LENGTH_SHORT).show()
            } catch (_: SecurityException) {
                Toast.makeText(context, R.string.my_link_unavailable, Toast.LENGTH_SHORT).show()
            }
        },
    )
}
