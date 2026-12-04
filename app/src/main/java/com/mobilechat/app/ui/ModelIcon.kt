package com.mobilechat.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.mobilechat.app.R

private val geminiModel = Regex("""(?<![a-z0-9])gemini(?![a-z])""", RegexOption.IGNORE_CASE)
private val deepSeekModel = Regex("""(?<![a-z0-9])deepseek(?![a-z])""", RegexOption.IGNORE_CASE)
private val openAiModel = Regex("""(?<![a-z0-9])(?:(?:chat)?gpt(?![a-z])|(?:openai|codex|o[134])(?![a-z0-9]))""", RegexOption.IGNORE_CASE)

internal fun modelIconResource(model: String): Int? = when {
    geminiModel.containsMatchIn(model) -> R.drawable.ic_model_gemini
    deepSeekModel.containsMatchIn(model) -> R.drawable.ic_model_deepseek
    openAiModel.containsMatchIn(model) -> R.drawable.ic_model_openai
    else -> null
}

@Composable
internal fun ModelIcon(model: String, modifier: Modifier = Modifier) {
    when (val resource = remember(model) { modelIconResource(model) }) {
        R.drawable.ic_model_gemini -> Icon(painterResource(resource), "Gemini", modifier, tint = Color.Unspecified)
        R.drawable.ic_model_deepseek -> Icon(painterResource(resource), "DeepSeek", modifier, tint = Color.Unspecified)
        R.drawable.ic_model_openai -> Icon(painterResource(resource), "OpenAI", modifier, tint = MaterialTheme.colorScheme.onSurface)
        else -> Icon(Icons.Default.SmartToy, null, modifier, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
