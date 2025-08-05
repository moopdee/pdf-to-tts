package com.example.pdftotts

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pdftotts.ui.theme.PdfToTtsTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.IOException
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private lateinit var tts: TextToSpeech
    private var pdfPages = mutableStateListOf<String>()
    private var currentPage by mutableStateOf(0)
    private var currentWord by mutableStateOf(-1)
    private var isTtsInitialized by mutableStateOf(false)
    

    private val openFileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                extractTextFromPdf(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        tts = TextToSpeech(this, this)

        setContent {
            val sharedPreferences = getSharedPreferences("tts_settings", Context.MODE_PRIVATE)
            var darkTheme by remember { mutableStateOf(sharedPreferences.getBoolean("dark_mode", false)) }

            DisposableEffect(sharedPreferences) {
                val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, key ->
                    if (key == "dark_mode") {
                        darkTheme = sharedPrefs.getBoolean("dark_mode", false)
                    }
                }
                sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
                onDispose {
                    sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener)
                }
            }

            PdfToTtsTheme(darkTheme = darkTheme) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(onClick = { openFile() }) {
                        Text("Select PDF")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    if (pdfPages.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Button(onClick = { play() }, enabled = isTtsInitialized) {
                                    Text("Play")
                                }
                                Button(onClick = { pause() }, enabled = isTtsInitialized) {
                                    Text("Pause")
                                }
                                Button(onClick = { stop() }, enabled = isTtsInitialized) {
                                    Text("Stop")
                                }
                                Button(onClick = { openSettings() }, enabled = isTtsInitialized) {
                                    Text("Settings")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(onClick = {
                                    if (currentPage > 0) {
                                        currentPage--
                                        currentWord = -1
                                    }
                                }, enabled = currentPage > 0) {
                                    Text("Previous")
                                }
                                Text("Page ${currentPage + 1} of ${pdfPages.size}")
                                Button(onClick = {
                                    if (currentPage < pdfPages.size - 1) {
                                        currentPage++
                                        currentWord = -1
                                    }
                                }, enabled = currentPage < pdfPages.size - 1) {
                                    Text("Next")
                                }
                            }
                        }
                        val scrollState = rememberScrollState()
                        Box(modifier = Modifier.weight(1f).padding(16.dp).verticalScroll(scrollState)) {
                            val annotatedString = buildAnnotatedString {
                                withStyle(style = SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp)) {
                                    val words = pdfPages[currentPage].split(" ")
                                    words.forEachIndexed { index, word ->
                                        if (index == currentWord) {
                                            withStyle(style = SpanStyle(background = Color.Yellow)) {
                                                append("$word ")
                                            }
                                        } else {
                                            append("$word ")
                                        }
                                    }
                                }
                            }
                            ClickableText(
                                text = annotatedString,
                                onClick = { offset ->
                                    val words = pdfPages[currentPage].split(" ")
                                    var charCount = 0
                                    var wordIndex = -1
                                    for ((index, word) in words.withIndex()) {
                                        charCount += word.length + 1 // +1 for the space
                                        if (offset < charCount) {
                                            wordIndex = index
                                            break
                                        }
                                    }
                                    if (wordIndex != -1) {
                                        currentWord = wordIndex
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun openFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/pdf"
        }
        openFileLauncher.launch(intent)
    }

    private fun openSettings() {
        val intent = Intent(this, SettingsActivity::class.java)
        startActivity(intent)
    }

    private fun extractTextFromPdf(uri: Uri) {
        try {
            val inputStream = contentResolver.openInputStream(uri)
            val document = PDDocument.load(inputStream)
            val stripper = PDFTextStripper()
            pdfPages.clear() // Clear previous PDF pages
            for (i in 1..document.numberOfPages) {
                stripper.startPage = i
                stripper.endPage = i
                pdfPages.add(stripper.getText(document))
            }
            document.close()
            currentPage = 0 // Reset to first page
            currentWord = -1 // Reset word selection
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    private fun play() {
        if (pdfPages.isNotEmpty() && pdfPages[currentPage] != null) {
            if (tts.isSpeaking) {
                tts.stop()
            }
            val words = pdfPages[currentPage].split(" ")
            var startIndex = currentWord
            if (startIndex == -1) {
                startIndex = 0
            }
            if (startIndex >= 0 && startIndex < words.size) {
                for (i in startIndex until words.size) {
                    val word = words[i]
                    val params = Bundle()
                    params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, i.toString())
                    tts.speak(word, TextToSpeech.QUEUE_ADD, params, i.toString())
                }
            }
        }
    }

    private fun pause() {
        if (tts.isSpeaking) {
            tts.stop()
        }
    }

    private fun stop() {
        if (tts.isSpeaking) {
            tts.stop()
        }
        currentWord = -1
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsInitialized = true
            applyTtsSettings()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    runOnUiThread {
                        currentWord = utteranceId?.toInt() ?: -1
                    }
                }

                override fun onDone(utteranceId: String?) {
                    runOnUiThread {
                        if (currentWord == pdfPages[currentPage].split(" ").size - 1) {
                            if (currentPage < pdfPages.size - 1) {
                                currentPage++
                                currentWord = -1
                                play()
                            } else {
                                currentWord = -1
                            }
                        }
                    }
                }

                override fun onError(utteranceId: String?) {}
            })
        }
    }

    private fun applyTtsSettings() {
        val sharedPreferences = getSharedPreferences("tts_settings", Context.MODE_PRIVATE)
        val voiceName = sharedPreferences.getString("voice_name", tts.defaultVoice.name)
        val speed = sharedPreferences.getFloat("speed", 1.0f)

        val voice = tts.voices.find { it.name == voiceName }
        if (voice != null) {
            tts.voice = voice
        } else {
            // Fallback to default voice if saved voice is not found
            tts.voice = tts.defaultVoice
        }

        tts.setSpeechRate(speed)
    }

    override fun onDestroy() {
        if (::tts.isInitialized) {
            if (tts.isSpeaking) {
                tts.stop()
            }
            tts.shutdown()
        }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (isTtsInitialized) {
            applyTtsSettings()
        }
    }
}