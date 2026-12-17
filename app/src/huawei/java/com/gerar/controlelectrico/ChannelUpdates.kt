package com.gerar.controlelectrico

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.gerar.controlelectrico.data.ElectricRepository

internal const val CHANNEL_NAME = "AppGallery"

@Composable
internal fun ChannelStartup(repository: ElectricRepository) = Unit

// Keep backup settings portable, but never use this URL in the store build.
internal fun normalizeGithubRepositoryUrl(rawUrl: String) = rawUrl

@Composable
internal fun ChannelUpdates(repository: ElectricRepository, updateRepositoryUrl: String, onRepositoryChange: (String) -> Unit) {
    FormCard(title = "Actualizaciones") {
        Text("AppGallery gestiona las actualizaciones de esta versión.")
    }
}
