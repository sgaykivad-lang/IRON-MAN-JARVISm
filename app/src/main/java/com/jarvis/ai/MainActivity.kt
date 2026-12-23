
package com.jarvis.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Cyan = Color(0xFF39D8FF)
private val Deep = Color(0xFF06111F)

class MainActivity : ComponentActivity() {

    private var tts: TextToSpeech? = null
    private var speech: SpeechRecognizer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
            }
        }

        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speech = SpeechRecognizer.createSpeechRecognizer(this)
        }

        setContent {
            JarvisScreen(
                activity = this,
                speak = { speak(it) },
                listen = { success, error -> listen(success, error) },
                command = { handleCommand(it) }
            )
        }
    }

    private fun speak(message: String) {
        tts?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "jarvis_reply"
        )
    }

    private fun listen(
        onResult: (String) -> Unit,
        onError: () -> Unit
    ) {
        val recognizer = speech ?: run {
            onError()
            return
        }

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                "hi-IN"
            )
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                "JARVIS सुन रहा है"
            )
        }

        recognizer.setRecognitionListener(
            object : RecognitionListener {

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )?.firstOrNull()

                    if (text != null) {
                        onResult(text)
                    } else {
                        onError()
                    }
                }

                override fun onError(error: Int) {
                    onError()
                }

                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
        )

        recognizer.startListening(intent)
    }

    private fun handleCommand(raw: String): String {
        val q = raw.lowercase(Locale.ROOT)

        return when {
            "समय" in q || "time" in q -> {
                "अभी समय है " +
                    SimpleDateFormat(
                        "hh:mm a",
                        Locale("hi", "IN")
                    ).format(Date())
            }

            "तारीख" in q || "date" in q -> {
                "आज " +
                    SimpleDateFormat(
                        "EEEE, d MMMM yyyy",
                        Locale("hi", "IN")
                    ).format(Date())
            }

            "बैटरी" in q || "battery" in q -> {
                val battery = registerReceiver(
                    null,
                    android.content.IntentFilter(
                        Intent.ACTION_BATTERY_CHANGED
                    )
                )

                val level = battery?.getIntExtra(
                    BatteryManager.EXTRA_LEVEL,
                    -1
                ) ?: -1

                "आपके फोन की बैटरी $level प्रतिशत है"
            }

            "यूट्यूब" in q || "youtube" in q -> {
                openApp("com.google.android.youtube")
                "यूट्यूब खोल रहा हूँ सर"
            }

            "गूगल" in q || "google" in q -> {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://www.google.com")
                    )
                )
                "गूगल खोल रहा हूँ सर"
            }

            else -> {
                "मैंने आपकी बात सुनी: $raw। " +
                "मेरा AI दिमाग अगले चरण में जोड़ा जाएगा।"
            }
        }
    }

    private fun openApp(packageName: String) {
        val launch = packageManager
            .getLaunchIntentForPackage(packageName)

        if (launch != null) {
            startActivity(launch)
        } else {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://www.youtube.com")
                )
            )
        }
    }

    override fun onDestroy() {
        speech?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun JarvisScreen(
    activity: Activity,
    speak: (String) -> Unit,
    listen: ((String) -> Unit, () -> Unit) -> Unit,
    command: (String) -> String
) {
    var status by remember {
        mutableStateOf("सिस्टम तैयार है")
    }

    var heard by remember {
        mutableStateOf("मुझे कोई कमांड दें")
    }

    var reply by remember {
        mutableStateOf(
            "नमस्ते सर। मैं JARVIS हूँ। आपकी सेवा में तैयार हूँ।"
        )
    }

    var listening by remember {
        mutableStateOf(false)
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->

        if (granted) {
            listening = true
            status = "सुन रहा हूँ..."

            listen(
                { text ->
                    heard = text
                    reply = command(text)
                    speak(reply)
                    listening = false
                    status = "सिस्टम तैयार है"
                },
                {
                    listening = false
                    status = "फिर से कोशिश करें"
                }
            )
        } else {
            status = "माइक्रोफोन की अनुमति जरूरी है"
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            background = Deep,
            surface = Color(0xFF0C2034)
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF06111F),
                            Color(0xFF0A2540),
                            Color(0xFF020810)
                        )
                    )
                )
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Spacer(Modifier.height(24.dp))

                Text(
                    "STARK INDUSTRIES",
                    color = Cyan,
                    fontSize = 12.sp,
                    letterSpacing = 4.sp
                )

                Text(
                    "J.A.R.V.I.S.",
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp
                )

                Text(
                    "PERSONAL AI ASSISTANT",
                    color = Cyan,
                    fontSize = 11.sp
                )

                Spacer(Modifier.height(34.dp))

                Box(
                    Modifier
                        .size(210.dp)
                        .background(
                            Color(0xFF0C2941),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(160.dp)
                            .background(
                                Color(0xFF103B58),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = "Microphone",
                            tint = Cyan,
                            modifier = Modifier.size(65.dp)
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                Text(status, color = Cyan)

                Spacer(Modifier.height(20.dp))

                InfoPanel("आपकी कमांड", heard)

                Spacer(Modifier.height(12.dp))

                InfoPanel("JARVIS का जवाब", reply)

                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (
                            ContextCompat.checkSelfPermission(
                                activity,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            listening = true
                            status = "सुन रहा हूँ..."

                            listen(
                                { text ->
                                    heard = text
                                    reply = command(text)
                                    speak(reply)
                                    listening = false
                                    status = "सिस्टम तैयार है"
                                },
                                {
                                    listening = false
                                    status = "फिर से कोशिश करें"
                                }
                            )
                        } else {
                            permission.launch(
                                Manifest.permission.RECORD_AUDIO
                            )
                        }
                    },
                    enabled = !listening,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (listening) "सुन रहा हूँ..."
                        else "JARVIS से बात करें",
                        fontSize = 17.sp
                    )
                }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { speak(reply) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("जवाब दोबारा सुनें")
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    "उदाहरण: समय बताओ • तारीख • बैटरी • YouTube खोलो",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun InfoPanel(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xCC102A40)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                color = Cyan,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(body, color = Color.White)
        }
    }
}
