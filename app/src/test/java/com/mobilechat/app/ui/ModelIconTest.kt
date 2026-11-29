package com.mobilechat.app.ui

import com.mobilechat.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelIconTest {
    @Test fun recognizesBrandedModelsThroughRelayPrefixes() {
        listOf("models/gemini-3-pro", "openai/google/GEMINI2.5-flash").forEach {
            assertEquals(R.drawable.ic_model_gemini, modelIconResource(it))
        }
        listOf("gpt-6.1-sol", "openrouter/openai/o3-mini", "chatgpt-4o-latest", "codex-mini").forEach {
            assertEquals(R.drawable.ic_model_openai, modelIconResource(it))
        }
        listOf("claude-sonnet", "gptlike-local", "o123", "mygemini").forEach {
            assertNull(modelIconResource(it))
        }
    }
}
