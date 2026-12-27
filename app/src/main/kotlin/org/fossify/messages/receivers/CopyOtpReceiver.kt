package org.fossify.messages.receivers

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import org.fossify.commons.extensions.notificationManager
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.R
import org.fossify.messages.extensions.conversationsDB
import org.fossify.messages.extensions.markThreadMessagesRead
import org.fossify.messages.helpers.THREAD_ID
import org.fossify.messages.helpers.refreshConversations

class CopyOtpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COPY_OTP) return
        val code = intent.getStringExtra(EXTRA_OTP_CODE).orEmpty()
        val threadId = intent.getLongExtra(THREAD_ID, 0L)
        if (code.isNotEmpty()) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("OTP", code))
            Handler(Looper.getMainLooper()).post {
                context.toast(context.getString(R.string.otp_copied, code))
            }
        }
        if (threadId != 0L) {
            context.notificationManager.cancel(threadId.hashCode())
            ensureBackgroundThread {
                context.markThreadMessagesRead(threadId)
                context.conversationsDB.markRead(threadId)
                refreshConversations()
            }
        }
    }

    companion object {
        const val ACTION_COPY_OTP = "com.ferhad.sms.action.COPY_OTP"
        const val EXTRA_OTP_CODE = "otp_code"
    }
}
