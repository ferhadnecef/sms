package org.fossify.messages.dialogs

import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.extensions.copyToClipboard
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.shareTextIntent
import org.fossify.messages.R
import org.fossify.messages.databinding.DialogSelectTextBinding
import org.fossify.messages.helpers.EmeraldThemeHelper

// helper dialog for selecting just a part of a message, not copying the whole into clipboard
class SelectTextDialog(val activity: BaseSimpleActivity, val text: String) {
    init {
        val binding = DialogSelectTextBinding.inflate(activity.layoutInflater).apply {
            dialogSelectTextValue.text = text
            dialogSelectTextValue.typeface = EmeraldThemeHelper.getFontTypeface(activity)
            dialogSelectTextValue.setTextSize(
                android.util.TypedValue.COMPLEX_UNIT_PX,
                EmeraldThemeHelper.getEffectiveTextSize(activity)
            )
        }

        fun selectedOrAll(): String {
            val tv = binding.dialogSelectTextValue
            val start = tv.selectionStart.coerceAtLeast(0)
            val end = tv.selectionEnd.coerceAtLeast(0)
            return if (start < end && end <= tv.text.length) {
                tv.text.subSequence(start, end).toString()
            } else {
                text
            }
        }

        activity.getAlertDialogBuilder()
            .setPositiveButton(org.fossify.commons.R.string.ok) { _, _ -> }
            .setNeutralButton(R.string.copy_short) { _, _ ->
                activity.copyToClipboard(selectedOrAll())
            }
            .setNegativeButton(R.string.send_short) { _, _ ->
                activity.shareTextIntent(selectedOrAll())
            }
            .apply {
                activity.setupDialogStuff(binding.root, this)
            }
    }
}
