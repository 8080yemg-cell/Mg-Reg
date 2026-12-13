package com.mg.reg.utils

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.widget.Button
import android.widget.EditText
import android.widget.TextView

object DialogThemeHelper {

    fun styleDialog(dialog: AlertDialog, context: Context) {
        dialog.window?.decorView?.setBackgroundColor(Color.parseColor("#23262B"))

        val titleId = context.resources.getIdentifier("alertTitle", "id", "android")
        if (titleId != 0) {
            dialog.findViewById<TextView>(titleId)?.setTextColor(Color.WHITE)
        }

        val msgId = android.R.id.message
        dialog.findViewById<TextView>(msgId)?.setTextColor(Color.WHITE)

        val buttons = listOfNotNull(
            dialog.getButton(AlertDialog.BUTTON_POSITIVE),
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE),
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
        )
        buttons.forEach { btn: Button ->
            btn.setTextColor(Color.WHITE)
            btn.textSize = 15f
        }
    }

    fun styleEditText(editText: EditText) {
        editText.setTextColor(Color.WHITE)
        editText.setHintTextColor(Color.parseColor("#CBD5E1"))
    }
}
