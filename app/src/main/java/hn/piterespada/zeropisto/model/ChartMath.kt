package hn.piterespada.zeropisto.model

import kotlin.math.atan2
import kotlin.math.hypot

/** Zero degrees is twelve o'clock. Gaps and the hole are intentionally not selectable. */
object ChartMath {
    fun hit(x: Float, y: Float, radius: Float, width: Float, amounts: List<Long>, gap: Float = 3f): Int? {
        require(radius > 0 && width > 0 && amounts.all { it >= 0 })
        val distance = hypot(x, y)
        if (distance < radius - width / 2 || distance > radius + width / 2) return null
        val total = amounts.sumOf { it.toDouble() }
        if (total == 0.0) return null
        val angle = (Math.toDegrees(atan2(y.toDouble(), x.toDouble())) + 450) % 360
        var start = 0.0
        amounts.forEachIndexed { i, amount ->
            val sweep = amount / total * 360
            if (angle >= start + gap / 2 && angle <= start + sweep - gap / 2) return i
            start += sweep
        }
        return null
    }
}
