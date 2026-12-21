package com.example.shutup.domain.mapping

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class Point2D(val x: Float, val y: Float)

data class RoomOutlineSummary(
    val points: List<Point2D>,
    val normalizedPoints: List<Point2D>,
    val stepCount: Int,
    val perimeterMeters: Float,
    val estimatedAreaSqMeters: Float
)

/**
 * Pure Kotlin Pedestrian Dead Reckoning (PDR) room outline builder.
 * Integrates (step + compass heading) into a normalized 2D polygon for Compose Canvas rendering.
 */
class PdrPolygonBuilder(private val stepLengthMeters: Float = 0.68f) {

    private val rawPoints = mutableListOf(Point2D(0f, 0f))
    private var stepCount = 0

    fun recordStep(headingDegrees: Float) {
        val last = rawPoints.last()
        val rad = Math.toRadians(headingDegrees.toDouble())
        // North (0°) = -Y on screen canvas, East (90°) = +X
        val nextX = last.x + (stepLengthMeters * sin(rad)).toFloat()
        val nextY = last.y - (stepLengthMeters * cos(rad)).toFloat()
        rawPoints.add(Point2D(nextX, nextY))
        stepCount += 1
    }

    fun reset() {
        rawPoints.clear()
        rawPoints.add(Point2D(0f, 0f))
        stepCount = 0
    }

    fun buildSummary(): RoomOutlineSummary {
        val pts = rawPoints.toList()
        val normalized = normalizeToUnitSquare(pts)
        val area = computePolygonArea(pts)
        val perimeter = stepCount * stepLengthMeters
        return RoomOutlineSummary(
            points = pts,
            normalizedPoints = normalized,
            stepCount = stepCount,
            perimeterMeters = perimeter,
            estimatedAreaSqMeters = area
        )
    }

    companion object {
        fun normalizeToUnitSquare(points: List<Point2D>): List<Point2D> {
            if (points.size <= 1) return listOf(Point2D(0.5f, 0.5f))
            val minX = points.minOf { it.x }
            val maxX = points.maxOf { it.x }
            val minY = points.minOf { it.y }
            val maxY = points.maxOf { it.y }
            val span = maxOf(maxX - minX, maxY - minY, 0.5f)
            val offsetX = (span - (maxX - minX)) / 2f
            val offsetY = (span - (maxY - minY)) / 2f

            return points.map { p ->
                Point2D(
                    x = ((p.x - minX + offsetX) / span).coerceIn(0f, 1f),
                    y = ((p.y - minY + offsetY) / span).coerceIn(0f, 1f)
                )
            }
        }

        /**
         * Shoelace formula for area of the closed walked polygon in square meters.
         */
        fun computePolygonArea(points: List<Point2D>): Float {
            if (points.size < 3) return 0f
            var sum = 0.0
            for (i in points.indices) {
                val a = points[i]
                val b = points[(i + 1) % points.size]
                sum += (a.x.toDouble() * b.y.toDouble()) - (b.x.toDouble() * a.y.toDouble())
            }
            return (abs(sum) * 0.5).toFloat()
        }
    }
}
