package io.github.vcastw.a56cam.ui

import android.content.Context
import android.util.AttributeSet
import android.view.TextureView

/** A camera preview that is always 3:4 (portrait), as wide as the screen. */
class AspectTextureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : TextureView(context, attrs) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, w * 4 / 3)
    }
}
