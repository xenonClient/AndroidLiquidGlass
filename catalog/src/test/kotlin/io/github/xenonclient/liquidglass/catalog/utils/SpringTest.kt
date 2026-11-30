package io.github.xenonclient.liquidglass.catalog.utils

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * A01: the closed-form spring against Compose's `FloatSpringSpec`. A02: retargeting keeps the
 * velocity. Trajectories go to `catalog/build/reports/spring/` as CSV.
 *
 * The Compose trajectories were written to `resources/frozen/spring-compose.csv` by :parity's
 * `FreezeOriginalTest` before the Compose modules were removed.
 */
class SpringTest {

    private val specs = listOf(
        SpringSpec(1f, 300f, 0.001f),
        SpringSpec(1f, 1000f, 0.001f),
        SpringSpec(0.7f, 250f, 0.001f),
        SpringSpec(0.6f, 250f, 0.001f),
        SpringSpec(0.5f, 300f, 0.001f)
    )

    private val reportDir = File(System.getProperty("user.dir"), "build/reports/spring").apply { mkdirs() }

    /** (damping ratio, stiffness, initial velocity) to the Compose (value, velocity) every 4 ms. */
    private val composeTrajectories: Map<Triple<Float, Float, Float>, List<Pair<Float, Float>>> by lazy {
        val text = checkNotNull(javaClass.classLoader!!.getResource("frozen/spring-compose.csv")).readText()
        text.lines().drop(1).filter { it.isNotBlank() }
            .map { it.split(',') }
            .groupBy({ Triple(it[0].toFloat(), it[1].toFloat(), it[2].toFloat()) }, { it[4].toFloat() to it[5].toFloat() })
    }

    @Test
    fun a01SpringMatchesCompose() {
        var worstValue = 0f
        var worstVelocity = 0f
        for (spec in specs) for (initialVelocity in listOf(0f, 5f)) {
            val compose = checkNotNull(composeTrajectories[Triple(spec.dampingRatio, spec.stiffness, initialVelocity)])
            check(compose.size == 251)
            val csv = StringBuilder("time_ms,compose_value,view_value,compose_velocity,view_velocity\n")
            for ((index, ms) in (0..1000 step 4).withIndex()) {
                val nanos = ms * 1_000_000L
                val (composeValue, composeVelocity) = compose[index]
                val value = springValueAt(spec, 0f, 1f, initialVelocity, nanos)
                val velocity = springVelocityAt(spec, 0f, 1f, initialVelocity, nanos)
                worstValue = maxOf(worstValue, abs(value - composeValue))
                worstVelocity = maxOf(worstVelocity, abs(velocity - composeVelocity))
                csv.append("$ms,$composeValue,$value,$composeVelocity,$velocity\n")
            }
            File(reportDir, "spring-d${spec.dampingRatio}-k${spec.stiffness.toInt()}-v${initialVelocity.toInt()}.csv")
                .writeText(csv.toString())
        }
        println("A01 worst value error $worstValue, worst velocity error $worstVelocity")
        assertTrue("A01 value error $worstValue", worstValue <= 1e-3f)
        assertTrue("A01 velocity error $worstVelocity", worstVelocity <= 1e-2f)
    }

    @Test
    fun a02RetargetingKeepsTheVelocity() {
        val clock = ManualClock()
        val spec = SpringSpec(1f, 1000f, 0.001f)
        val animatable = Animatable(0f, 0.001f, clock)
        val csv = StringBuilder("time_ms,value,velocity\n")
        animatable.animateTo(1f, spec)
        var elapsed = 0L
        while (elapsed < 80) {
            clock.advance()
            elapsed += 4
            csv.append("$elapsed,${animatable.value},${animatable.velocity}\n")
        }
        val velocityBefore = animatable.velocity
        val valueBefore = animatable.value
        assertTrue("not moving at 80 ms", velocityBefore > 1f)

        animatable.animateTo(0f, spec)
        // First frame of the new animation: play time 0, same value and velocity.
        clock.advance()
        elapsed += 4
        csv.append("$elapsed,${animatable.value},${animatable.velocity}\n")
        val velocityAfter = animatable.velocity
        val valueAfter = animatable.value
        clock.advance()
        elapsed += 4
        csv.append("$elapsed,${animatable.value},${animatable.velocity}\n")
        repeat(100) {
            clock.advance()
            elapsed += 4
            csv.append("$elapsed,${animatable.value},${animatable.velocity}\n")
        }
        File(reportDir, "retarget-at-80ms.csv").writeText(csv.toString())
        println("A02 before $valueBefore/$velocityBefore after $valueAfter/$velocityAfter")
        assertTrue("A02 velocity jumped from $velocityBefore to $velocityAfter", abs(velocityAfter - velocityBefore) < 1e-3f)
        assertTrue("A02 value jumped", abs(valueAfter - valueBefore) < 1e-6f)
    }
}
