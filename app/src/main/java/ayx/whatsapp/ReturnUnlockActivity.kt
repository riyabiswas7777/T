package ayx.whatsapp

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle

/** Covers an existing task while preserving its open chat, draft and pending activity results. */
class ReturnUnlockActivity : FragmentActivity() {
    private var generation by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        setContent {
            val epoch = generation
            key(epoch) {
                MaterialTheme {
                    ProtectionGate(this, true) {
                        if (epoch == generation && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                            setResult(Activity.RESULT_OK)
                            finish()
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        generation++
        super.onStop()
    }
}
