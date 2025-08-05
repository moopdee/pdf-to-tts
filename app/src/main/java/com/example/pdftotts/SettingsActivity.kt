package com.example.pdftotts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
class SettingsActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private lateinit var tts: TextToSpeech
    private var voices by mutableStateOf<List<Voice>>(emptyList())
    private var isTtsInitialized by mutableStateOf(false)
    private var selectedVoiceName by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)

        setContent {
            val sharedPreferences = getSharedPreferences("tts_settings", Context.MODE_PRIVATE)
            
            val savedVoiceName = sharedPreferences.getString("voice_name", "")
            val savedSpeed = sharedPreferences.getFloat("speed", 1.0f)
            val isDarkMode = sharedPreferences.getBoolean("dark_mode", false)

            selectedVoiceName = sharedPreferences.getString("voice_name", "") ?: ""
            var speed by remember { mutableStateOf(savedSpeed) }
            var darkMode by remember { mutableStateOf(isDarkMode) }

            val LightColorScheme = lightColorScheme(
                primary = Color(0xFF6200EE),
                secondary = Color(0xFF03DAC6),
                tertiary = Color(0xFF3700B3),
                background = Color.White,
                surface = Color.White,
                onPrimary = Color.White,
                onSecondary = Color.Black,
                onTertiary = Color.White,
                onBackground = Color.Black,
                onSurface = Color.Black,
            )

            val DarkColorScheme = darkColorScheme(
                primary = Color(0xFFBB86FC),
                secondary = Color(0xFF03DAC6),
                tertiary = Color(0xFF3700B3),
                background = Color.Black,
                surface = Color.Black,
                onPrimary = Color.Black,
                onSecondary = Color.Black,
                onTertiary = Color.White,
                onBackground = Color.White,
                onSurface = Color.White,
            )

            val colors = if (darkMode) DarkColorScheme else LightColorScheme

            MaterialTheme(
                colorScheme = colors
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                Text("Voice Settings", style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(16.dp))

                if (!isTtsInitialized) {
                    CircularProgressIndicator()
                } else {
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        Button(onClick = { expanded = true }) {
                            Text(voices.find { it.name == selectedVoiceName }?.name ?: "Select Voice")
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            voices.forEach { voice ->
                                DropdownMenuItem(text = { Text(voice.name) }, onClick = {
                                    selectedVoiceName = voice.name
                                    expanded = false
                                })
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = {
                    val selectedVoice = voices.find { it.name == selectedVoiceName }
                    if (selectedVoice != null) {
                        tts.voice = selectedVoice
                        tts.setSpeechRate(speed)
                        tts.speak("Hey", TextToSpeech.QUEUE_FLUSH, null, null)
                    }
                }, enabled = isTtsInitialized) {
                    Text("Demo")
                }

                Spacer(modifier = Modifier.height(32.dp))

                Text("Speed Settings", style = MaterialTheme.typography.headlineMedium)
                Slider(
                    value = speed,
                    onValueChange = { speed = it },
                    valueRange = 0.5f..10.0f,
                    steps = 19
                )
                Text(String.format("%.2fx", speed))

                Spacer(modifier = Modifier.height(32.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark Mode")
                    Spacer(modifier = Modifier.width(16.dp))
                    Switch(checked = darkMode, onCheckedChange = { darkMode = it })
                }

                Spacer(modifier = Modifier.height(32.dp))

                Row {
                    Button(onClick = {
                        with(sharedPreferences.edit()) {
                            putString("voice_name", selectedVoiceName)
                            putFloat("speed", speed)
                            putBoolean("dark_mode", darkMode)
                            apply()
                        }
                        finish()
                    }) {
                        Text("Save")
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Button(onClick = { finish() }) {
                        Text("Cancel")
                    }
                }
            }
        }
        }
    }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsInitialized = true
            voices = tts.voices.toList()
            if (tts.defaultVoice != null) {
                val sharedPreferences = getSharedPreferences("tts_settings", Context.MODE_PRIVATE)
                selectedVoiceName = sharedPreferences.getString("voice_name", tts.defaultVoice.name) ?: ""
            }
        }
    }

    override fun onDestroy() {
        if (::tts.isInitialized) {
            tts.shutdown()
        }
        super.onDestroy()
    }
}
