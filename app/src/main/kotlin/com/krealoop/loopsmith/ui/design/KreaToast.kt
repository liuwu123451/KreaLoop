package com.krealoop.loopsmith.ui.design

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.TextView
import android.widget.Toast

/** App-wide Toast with a black rounded background and white text. */
fun showKreaToast(
    context: Context,
    message: CharSequence,
    long: Boolean = false,
) {
    val density = context.resources.displayMetrics.density
    val text = TextView(context).apply {
        this.text = message
        setTextColor(Color.WHITE)
        textSize = 14f
        gravity = Gravity.CENTER
        isSingleLine = true
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
        maxWidth = (context.resources.displayMetrics.widthPixels - (32 * density).toInt())
        setPadding(
            (18 * density).toInt(),
            (12 * density).toInt(),
            (18 * density).toInt(),
            (12 * density).toInt(),
        )
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.BLACK)
            cornerRadius = 18 * density
            setStroke((1 * density).toInt(), 0x33FFFFFF)
        }
    }
    Toast(context.applicationContext).apply {
        duration = if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        view = text
    }.show()
}
