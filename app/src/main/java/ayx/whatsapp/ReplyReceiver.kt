package ayx.whatsapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val jid = intent.getStringExtra(NotificationHelper.EXTRA_JID) ?: return
        val reply = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(NotificationHelper.KEY_REPLY)?.toString()
        if (reply.isNullOrBlank()) return
        // v291: the reply goes to the account the notification came from
        // (its gateway port), not necessarily the active account — a reply
        // to an account-2 message must send FROM account 2.
        val accountId = intent.getStringExtra(NotificationHelper.EXTRA_ACCOUNT) ?: "1"
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            // Reliable send: retries + server-side queue when the socket is
            // down (same fix as the in-app composer), so a notification
            // reply is never silently lost either.
            try { GatewayClient.sendTextReliableOn(GatewayClient.portForAccount(accountId), jid, reply) } catch (_: Exception) {}
            finally {
                NotificationHelper.cancel(context, jid, accountId)
                pending.finish()
            }
        }
    }
}
