package docModels

import androidx.lifecycle.ViewModel

class SettingsViewModel: ViewModel()
{
    val models=listOf<String>(
        "qwen.gguf",
        "tinyLlama.gguf"
    )
}