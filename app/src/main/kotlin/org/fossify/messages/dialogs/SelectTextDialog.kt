package org.fossify.messages.dialogs

import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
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
                activity.setupDialogStuff(binding.root, this) { dialog ->
                    val btnNeutral = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                    val btnNegative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                    val btnPositive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    val bar = btnPositive?.parent as? LinearLayout
                    if (bar != null) {
                        for (i in 0 until bar.childCount) {
                            val child = bar.getChildAt(i)
                            if (child !is Button) {
                                child.visibility = View.GONE
                            }
                        }
                        listOfNotNull(btnNeutral, btnNegative, btnPositive).forEach { btn ->
                            val lp = (btn.layoutParams as? LinearLayout.LayoutParams)
                                ?: LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT)
                            lp.width = 0
                            lp.weight = 1f
                            btn.layoutParams = lp
                            btn.gravity = Gravity.CENTER
                            btn.isSingleLine = true
                            btn.setPadding(4, btn.paddingTop, 4, btn.paddingBottom)
                        }
                    }
                }
            }
    }
}
