package com.sapuseven.untis.core.ui.mega

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * MEGA Untis: „Liquid Glass“ für die schwebende Leiste.
 *
 * Das Glas ist gewölbt: Am Rand wird der Inhalt dahinter gebrochen (mit leichtem Farbsaum), Licht liegt auf der
 * Kante, und die Auswahl ist eine Linse, die wie ein Tropfen von Knopf zu Knopf gleitet. Das Aussehen orientiert
 * sich am Liquid-Glass-Patch von Morphe (https://github.com/MorpheApp/morphe-patches); der Code ist eigenständig.
 *
 * Braucht Android 13 (AGSL-Shader). Darunter, im Energiesparmodus und ohne Glas-Unschärfe bleibt das bisherige Glas.
 */

/** Einstellungen des flüssigen Glases (Anteile von 0 bis 1) */
@Immutable
data class MegaLiquid(
	val enabled: Boolean = true,
	/** Wie stark der Rand den Inhalt dahinter verbiegt */
	val refraction: Float = 0.6f,
	/** Farbsaum an den gebrochenen Kanten */
	val dispersion: Float = 0.25f,
	val blur: Dp = 6.dp,
	val tint: Float = 0.4f,
	/** Lichtkanten und Glanz */
	val gloss: Float = 0.6f,
	/** Finger auf der Leiste ziehen, um die Seite zu wechseln */
	val drag: Boolean = true,
)

/** Kann dieses Handy das flüssige Glas zeichnen? */
val megaLiquidSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Flüssiges Glas ist an, wird unterstützt und die Unschärfe ist nicht (z. B. vom Energiesparmodus) ausgeschaltet */
val MegaDesign.liquidActive: Boolean get() = liquid.enabled && glassBlur && megaLiquidSupported

private const val AGSL_SHAPES = """
float sdBox(float2 p, float4 r, float rad) {
	float2 c = (r.xy + r.zw) * 0.5;
	float2 h = (r.zw - r.xy) * 0.5;
	float2 q = abs(p - c) - h + rad;
	return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - rad;
}
float2 boxNormal(float2 p, float4 r, float rad) {
	float2 d = p - (r.xy + r.zw) * 0.5;
	float2 h = (r.zw - r.xy) * 0.5;
	float2 s = float2(d.x < 0.0 ? -1.0 : 1.0, d.y < 0.0 ? -1.0 : 1.0);
	float2 q = abs(d) - h + rad;
	if (q.x > 0.0 && q.y > 0.0) return s * normalize(q);
	return q.x > q.y ? float2(s.x, 0.0) : float2(0.0, s.y);
}
float bulge(float d, float width) {
	float t = clamp(1.0 + d / width, 0.0, 1.0);
	return 1.0 - sqrt(max(1.0 - t * t, 0.0));
}
"""

/** Glasfläche der Leiste samt Auswahl-Linse; „content“ ist der (leicht verschwommene) Inhalt dahinter */
internal const val AGSL_GLASS = "uniform shader content;" + """
uniform float2 size;
uniform float px;
uniform float refraction;
uniform float dispersion;
uniform float tint;
uniform float gloss;
uniform float dark;
uniform float4 tintColor;
uniform float4 lens;
uniform float lensOn;
uniform float lift;
uniform float4 lensColor;
""" + AGSL_SHAPES + """
float2 inside(float2 p) { return clamp(p, float2(1.0), size - 1.0); }

float3 light(float3 col, float d, float2 n, float amount) {
	float edge = smoothstep(-1.6 * px, -0.2 * px, d);
	float spec = pow(abs(dot(n, normalize(float2(-0.5, -0.86)))), 2.0);
	col *= 1.0 - (1.0 - dark) * 0.16 * edge * amount;
	col += edge * amount * (0.18 + 0.72 * spec);
	col += bulge(d, 9.0 * px) * max(n.y, 0.0) * 0.16 * amount;
	return col;
}

half4 main(float2 p) {
	float4 bar = float4(0.0, 0.0, size);
	float rad = size.y * 0.5;
	float d = sdBox(p, bar, rad);
	if (d > 1.0) return half4(0.0);
	float2 n = boxNormal(p, bar, rad);
	float2 q = p - n * refraction * 26.0 * px * bulge(d, 18.0 * px);

	float lensRad = (lens.w - lens.y) * 0.5;
	float ld = lensOn > 0.0 ? sdBox(p, lens, lensRad) : 1000.0;
	float2 ln = float2(0.0, 1.0);
	if (ld < 0.0) {
		ln = boxNormal(p, lens, lensRad);
		float2 c = (lens.xy + lens.zw) * 0.5;
		q = c + (q - c) * (1.0 - 0.12 * lift);
		q -= ln * refraction * (10.0 + 10.0 * lift) * px * bulge(ld, 12.0 * px);
	}

	float2 off = q - p;
	float k = dispersion * 0.35;
	float3 col = float3(
		content.eval(inside(p + off * (1.0 + k))).r,
		content.eval(inside(q)).g,
		content.eval(inside(p + off * (1.0 - k))).b
	);
	float lum = dot(col, float3(0.2126, 0.7152, 0.0722));
	col = clamp(mix(float3(lum), col, 1.25), 0.0, 1.0);
	col = mix(col, tintColor.rgb, tint);
	float mask = clamp(0.5 - ld, 0.0, 1.0);
	col = mix(col, lensColor.rgb, mask * lensColor.a);
	col += gloss * 0.07 * (1.0 - p.y / size.y);
	col = light(col, d, n, gloss);
	if (ld < 0.0) col = light(col, ld, ln, gloss * (0.6 + 0.4 * lift));

	float a = clamp(0.5 - d, 0.0, 1.0);
	return half4(half3(clamp(col, 0.0, 1.0) * a), half(a));
}
"""

/** Vergrößert Symbole und Beschriftung unter der Linse, solange sie sich bewegt */
internal const val AGSL_LENS = "uniform shader content;" + """
uniform float px;
uniform float refraction;
uniform float4 lens;
uniform float lift;
""" + AGSL_SHAPES + """
half4 main(float2 p) {
	float rad = (lens.w - lens.y) * 0.5;
	float d = sdBox(p, lens, rad);
	if (d >= 0.0) return content.eval(p);
	float2 c = (lens.xy + lens.zw) * 0.5;
	float2 q = c + (p - c) * (1.0 - 0.12 * lift);
	q -= boxNormal(p, lens, rad) * lift * refraction * 14.0 * px * bulge(d, 12.0 * px);
	return content.eval(q);
}
"""

/** Die beiden Shader der Leiste; `null`, wenn das Handy sie nicht kann */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class MegaLiquidShaders {
	private val glass = RuntimeShader(AGSL_GLASS)
	private val lens = RuntimeShader(AGSL_LENS)

	fun glassEffect(
		size: Size, density: Float, liquid: MegaLiquid, dark: Boolean, tint: Color, lensRect: Rect?, lift: Float, lensColor: Color,
	) = glass.run {
		setFloatUniform("size", size.width, size.height)
		setFloatUniform("px", density)
		setFloatUniform("refraction", liquid.refraction)
		setFloatUniform("dispersion", liquid.dispersion)
		setFloatUniform("tint", liquid.tint)
		setFloatUniform("gloss", liquid.gloss)
		setFloatUniform("dark", if (dark) 1f else 0f)
		setFloatUniform("tintColor", tint.red, tint.green, tint.blue, 1f)
		setRect("lens", lensRect ?: Rect.Zero)
		setFloatUniform("lensOn", if (lensRect == null) 0f else 1f)
		setFloatUniform("lift", lift)
		setFloatUniform("lensColor", lensColor.red, lensColor.green, lensColor.blue, lensColor.alpha)
		RenderEffect.createRuntimeShaderEffect(this, "content").asComposeRenderEffect()
	}

	fun lensEffect(density: Float, liquid: MegaLiquid, lensRect: Rect, lift: Float) = lens.run {
		setFloatUniform("px", density)
		setFloatUniform("refraction", liquid.refraction)
		setRect("lens", lensRect)
		setFloatUniform("lift", lift)
		RenderEffect.createRuntimeShaderEffect(this, "content").asComposeRenderEffect()
	}

	private fun RuntimeShader.setRect(name: String, r: Rect) = setFloatUniform(name, r.left, r.top, r.right, r.bottom)
}

/** Shader anlegen; scheitert das auf einem Handy, bleibt das bisherige Glas statt eines Absturzes */
@Composable
internal fun rememberLiquidShaders(active: Boolean): MegaLiquidShaders? = remember(active) {
	if (active && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runCatching { MegaLiquidShaders() }.getOrNull() else null
}
