package org.fossify.messages.models

import android.content.Context

class SimpleVCard

data class VCardWrapper(
    val vCard: SimpleVCard,
    val fullName: String?,
    val properties: List<VCardPropertyWrapper>,
    var expanded: Boolean = false
) {
    companion object {
        fun from(context: Context, vCard: SimpleVCard): VCardWrapper =
            VCardWrapper(vCard, null, emptyList())
    }
}

data class VCardPropertyWrapper(val value: String, val type: String, val property: Any)
