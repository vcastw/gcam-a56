package io.github.vcastw.a56cam.ui

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import kotlin.math.roundToInt

/** Simple list of sliders, one per knob. Changes are saved right away. */
class SettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        build()
    }

    private fun build() {
        var params = Knobs.load(this)
        val pad = (16 * resources.displayMetrics.density).roundToInt()
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        list.addView(TextView(this).apply {
            text = "Factor knobs: 1.0 means normal. This app has no internet access; " +
                "these settings stay on your phone."
            setPadding(0, 0, 0, pad)
        })

        for (knob in Knobs.all) {
            val title = TextView(this).apply { textSize = 16f }
            val help = TextView(this).apply { text = knob.help; alpha = 0.7f }
            val steps = ((knob.max - knob.min) / knob.step).roundToInt()
            fun show(v: Float) {
                title.text = if (knob.step >= 1f) "${knob.title}: ${v.roundToInt()}" else "${knob.title}: ${"%.2f".format(v)}"
            }
            val bar = SeekBar(this).apply {
                max = steps
                progress = ((knob.get(params) - knob.min) / knob.step).roundToInt()
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar, progress: Int, fromUser: Boolean) {
                        val v = knob.min + progress * knob.step
                        show(v)
                        if (fromUser) {
                            params = knob.set(params, v).sanitized()
                            Knobs.save(this@SettingsActivity, params)
                        }
                    }
                    override fun onStartTrackingTouch(sb: SeekBar) {}
                    override fun onStopTrackingTouch(sb: SeekBar) {}
                })
            }
            show(knob.get(params))
            list.addView(title)
            list.addView(help)
            list.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = pad })
        }

        list.addView(Switch(this).apply {
            text = "Phone's own noise reduction on each photo"
            isChecked = params.phoneNoiseReduction
            setOnCheckedChangeListener { _, checked ->
                params = params.copy(phoneNoiseReduction = checked)
                Knobs.save(this@SettingsActivity, params)
            }
        })

        list.addView(Button(this).apply {
            text = "Reset all to default"
            setOnClickListener {
                Knobs.reset(this@SettingsActivity)
                build()
            }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = pad })

        setContentView(ScrollView(this).apply { addView(list) })
    }
}
