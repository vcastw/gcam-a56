package io.github.vcastw.a56cam.pipeline

/**
 * The "knobs" of A56Cam. Like in the GCam mods, 1.0 means "normal" for every factor.
 * Lower = less of the effect, higher = more.
 */
data class Params(
    /** Photos in a normal burst. More = cleaner, but slower. */
    val frames: Int = 8,
    /** Photos in a burst when it is dark (ISO above [nightIsoThreshold]). */
    val nightFrames: Int = 15,
    /** Sensor sensitivity (ISO) above which the night burst is used. */
    val nightIsoThreshold: Int = 800,
    /** How willing the merge is to mix photos that look different. Lower = fewer ghosts. */
    val mergeRobustness: Float = 1.0f,
    /** Extra cleaning of brightness grain after the merge. */
    val lumaDenoise: Float = 1.0f,
    /** Extra cleaning of color speckles after the merge. */
    val chromaDenoise: Float = 1.0f,
    /** Edge sharpness. */
    val sharpen: Float = 1.0f,
    /** How much dark areas are brightened. */
    val shadows: Float = 1.0f,
    /** Mid-tone brightness curve. Above 1 = brighter mid-tones. */
    val gamma: Float = 1.0f,
    /** Color strength. */
    val saturation: Float = 1.0f,
    /** Let the phone's own noise reduction run on each photo before our merge. */
    val phoneNoiseReduction: Boolean = false,
    /** JPEG quality, 50..100. */
    val jpegQuality: Int = 95,
) {
    fun sanitized(): Params = copy(
        frames = frames.coerceIn(1, 30),
        nightFrames = nightFrames.coerceIn(1, 30),
        nightIsoThreshold = nightIsoThreshold.coerceIn(50, 12800),
        mergeRobustness = mergeRobustness.coerceIn(0.1f, 4f),
        lumaDenoise = lumaDenoise.coerceIn(0f, 4f),
        chromaDenoise = chromaDenoise.coerceIn(0f, 4f),
        sharpen = sharpen.coerceIn(0f, 4f),
        shadows = shadows.coerceIn(0f, 3f),
        gamma = gamma.coerceIn(0.5f, 2f),
        saturation = saturation.coerceIn(0f, 2f),
        jpegQuality = jpegQuality.coerceIn(50, 100),
    )

    /** How many photos to take for a scene measured at [iso]. */
    fun burstSizeFor(iso: Int): Int = if (iso >= nightIsoThreshold) nightFrames else frames
}
