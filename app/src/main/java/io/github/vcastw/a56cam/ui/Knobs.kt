package io.github.vcastw.a56cam.ui

import android.content.Context
import io.github.vcastw.a56cam.pipeline.Params

/** One adjustable setting in the settings screen. */
data class Knob(
    val key: String,
    val title: String,
    val help: String,
    val min: Float,
    val max: Float,
    val step: Float,
    val get: (Params) -> Float,
    val set: (Params, Float) -> Params,
)

/** All knobs, and saving/loading them on the phone (never sent anywhere). */
object Knobs {
    val all: List<Knob> = listOf(
        Knob("frames", "Photos per burst", "More photos = less grain, a bit slower.", 1f, 30f, 1f,
            { it.frames.toFloat() }, { p, v -> p.copy(frames = v.toInt()) }),
        Knob("nightFrames", "Photos per burst at night", "Used when the scene is dark.", 1f, 30f, 1f,
            { it.nightFrames.toFloat() }, { p, v -> p.copy(nightFrames = v.toInt()) }),
        Knob("nightIso", "Night starts at ISO", "Lower = night burst is used more often.", 100f, 6400f, 100f,
            { it.nightIsoThreshold.toFloat() }, { p, v -> p.copy(nightIsoThreshold = v.toInt()) }),
        Knob("mergeRobustness", "Merge strength", "Higher mixes more (cleaner). Lower avoids ghosts of moving things.", 0.1f, 4f, 0.1f,
            { it.mergeRobustness }, { p, v -> p.copy(mergeRobustness = v) }),
        Knob("lumaDenoise", "Grain cleaning", "Cleans brightness grain left after the merge.", 0f, 4f, 0.1f,
            { it.lumaDenoise }, { p, v -> p.copy(lumaDenoise = v) }),
        Knob("chromaDenoise", "Color speckle cleaning", "Cleans colored dots.", 0f, 4f, 0.1f,
            { it.chromaDenoise }, { p, v -> p.copy(chromaDenoise = v) }),
        Knob("sharpen", "Sharpness", "How crisp edges look.", 0f, 4f, 0.1f,
            { it.sharpen }, { p, v -> p.copy(sharpen = v) }),
        Knob("shadows", "Shadow brightness", "How much dark areas are brightened.", 0f, 3f, 0.1f,
            { it.shadows }, { p, v -> p.copy(shadows = v) }),
        Knob("gamma", "Mid-tones", "Above 1 = brighter mid-tones.", 0.5f, 2f, 0.05f,
            { it.gamma }, { p, v -> p.copy(gamma = v) }),
        Knob("saturation", "Color strength", "1 = natural.", 0f, 2f, 0.05f,
            { it.saturation }, { p, v -> p.copy(saturation = v) }),
        Knob("jpegQuality", "JPEG quality", "Higher = bigger files, more detail.", 50f, 100f, 1f,
            { it.jpegQuality.toFloat() }, { p, v -> p.copy(jpegQuality = v.toInt()) }),
    )

    private const val PREFS = "knobs"
    private const val PHONE_NR = "phoneNoiseReduction"

    fun load(context: Context): Params {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var p = Params()
        for (k in all) if (sp.contains(k.key)) p = k.set(p, sp.getFloat(k.key, k.get(p)))
        p = p.copy(phoneNoiseReduction = sp.getBoolean(PHONE_NR, p.phoneNoiseReduction))
        return p.sanitized()
    }

    fun save(context: Context, params: Params) {
        val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        for (k in all) e.putFloat(k.key, k.get(params))
        e.putBoolean(PHONE_NR, params.phoneNoiseReduction)
        e.apply()
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
