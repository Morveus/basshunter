package io.github.morveus.basshunter.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.github.morveus.basshunter.audio.ToneEngine

class MainActivity : ComponentActivity() {
    private lateinit var state: HunterState
    private lateinit var engine: ToneEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Un balayage dure longtemps : l'écran de veille couperait le son.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        state = HunterState(getSharedPreferences("basshunter", MODE_PRIVATE))
        state.onExit = { finish() }
        engine = ToneEngine(applicationContext)
        setContent { HunterScreen(state) }
    }

    override fun onStart() {
        super.onStart()
        state.silence()
        val status = engine.start()
        state.engine = engine
        state.output = status
        state.push()
        // Le routage vers l'appareil HDMI est parfois connu un peu après play().
        lifecycleScope.launch {
            delay(800)
            val routed = engine.routedTo()
            if (routed != null && state.output?.routedTo == null) state.output = state.output?.copy(routedTo = routed)
        }
    }

    override fun onStop() {
        state.silence()
        engine.stop()
        state.engine = null
        super.onStop()
    }

    // Faux positif androidx : l'override public d'Activity est marqué restreint.
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        state.onKey(event) || super.dispatchKeyEvent(event)
}
