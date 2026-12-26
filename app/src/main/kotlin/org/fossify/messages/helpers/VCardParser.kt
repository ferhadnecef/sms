package org.fossify.messages.helpers

import android.content.Context
import android.net.Uri
import org.fossify.messages.models.SimpleVCard

fun parseVCardFromUri(context: Context, uri: Uri, callback: (vCards: List<SimpleVCard>) -> Unit) {
    callback(emptyList())
}

fun SimpleVCard.parseNameFromVCard(): String? = null
