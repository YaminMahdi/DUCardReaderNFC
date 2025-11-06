package com.mlab.nfc

import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.mlab.nfc.ui.theme.NFCTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val nfcAdapter: NfcAdapter by lazy { NfcAdapter.getDefaultAdapter(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (!nfcAdapter.isEnabled) {
            startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
        }
        setContent {
            var cardInfo: CardInfo? by rememberSaveable { mutableStateOf(null) }
            val lifecycleOwner = LocalLifecycleOwner.current
            NFCTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    CardInfoScreen(
                        cardInfo,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        nfcAdapter.enableReaderMode(this@MainActivity, {
                            onTagDiscovered(it){ info ->
                                cardInfo = info
                            }
                        }, READER_FLAGS, null)
                    }
                    if (event == Lifecycle.Event.ON_PAUSE){
                        nfcAdapter.disableReaderMode(this@MainActivity)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
        }
    }

    private fun onTagDiscovered(tag: Tag?, onCardFound : (CardInfo) -> Unit) {
        tag ?: return

        Log.d("MainActivity", "Tag technologies: ${tag.techList.joinToString()}")
        Log.d("MainActivity", "Tag ID (hex): ${tag.id.joinToString("") { "%02X".format(it) }}")

        val iso = IsoDep.get(tag) ?: run {
            Log.e("MainActivity", "Not an IsoDep card")
            return
        }

        lifecycleScope.launch {
            try {
                val cardInfo = DUCardReader.discoverAndReadCard(iso)
                cardInfo?.let {
                    onCardFound(it)
                    Log.d("MainActivity", "====== CARD RESULTS ======")
                    Log.d("MainActivity", "Found ${it.applications.size} applications")
                    Log.d("MainActivity", "Full data: ${it.data}")
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error reading card", e)
            }
        }
    }
    companion object {
        private const val READER_FLAGS = (NfcAdapter.FLAG_READER_NFC_A
                or NfcAdapter.FLAG_READER_NFC_B
                or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK)
    }
}