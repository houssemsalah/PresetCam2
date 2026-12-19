package com.presetcam.domain.panorama

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A textured world wrapped around the camera, and perspective photos of it taken at chosen
 * angles and exposures: ground truth for the stitcher tests.
 */
class SyntheticScene(private val seed: Int = 7, private val flat: Boolean = false) {

    /** Colour of the world at angle [theta] (radians) and cylinder height [h] (tan of elevation). */
    fun world(theta: Double, h: Double): Triple<Double, Double, Double> {
        if (flat) return Triple(150.0 + 4 * h, 170.0 + 4 * h, 205.0 + 4 * h)
        val n1 = noise(theta * 9.0, h * 9.0, 0)
        val n2 = noise(theta * 23.0, h * 23.0, 1)
        val n3 = noise(theta * 61.0, h * 61.0, 2)
        val base = 0.55 * n1 + 0.3 * n2 + 0.15 * n3
        val r = 50.0 + 140.0 * base
        val g = 55.0 + 130.0 * (0.6 * base + 0.4 * noise(theta * 13.0, h * 13.0, 3))
        val b = 60.0 + 120.0 * (0.5 * base + 0.5 * noise(theta * 7.0, h * 7.0, 4))
        return Triple(r, g, b)
    }

    /** A W×H photo with focal length [f] px, turned to [yaw], rolled by [roll], brightness × [exposure]. */
    fun photo(w: Int, h: Int, f: Double, yaw: Double, roll: Double = 0.0, exposure: Double = 1.0, pitch: Double = 0.0): ArgbImage {
        val out = ArgbImage(w, h)
        val cx = (w - 1) / 2.0
        val cy = (h - 1) / 2.0
        val cr = cos(roll)
        val sr = sin(roll)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val sx = x - cx
                val sy = y - cy
                val xr = sx * cr + sy * sr
                val yr = -sx * sr + sy * cr
                val theta = yaw + atan2(xr, f)
                val hgt = yr / sqrt(xr * xr + f * f) - pitch
                val (r, g, b) = world(theta, hgt)
                out.pixels[y * w + x] = rgb(r * exposure, g * exposure, b * exposure)
            }
        }
        return out
    }

    /** The world unrolled at [f] px per radian: column u is angle theta0 + u / f, row v is height (v - vc) / f. */
    fun truth(width: Int, height: Int, f: Double, theta0: Double, vc: Double): ArgbImage {
        val out = ArgbImage(width, height)
        for (v in 0 until height) for (u in 0 until width) {
            val (r, g, b) = world(theta0 + u / f, (v - vc) / f)
            out.pixels[v * width + u] = rgb(r, g, b)
        }
        return out
    }

    private fun rgb(r: Double, g: Double, b: Double): Int {
        fun c(v: Double) = (v + 0.5).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    }

    private fun hash(x: Int, y: Int, k: Int): Double {
        var n = x * 374761393 + y * 668265263 + (seed * 31 + k) * 1274126177
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return (n and 0xFFFFFF) / 16777215.0
    }

    private fun noise(x: Double, y: Double, k: Int): Double {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = smooth(x - x0)
        val fy = smooth(y - y0)
        val a = hash(x0, y0, k) + (hash(x0 + 1, y0, k) - hash(x0, y0, k)) * fx
        val b = hash(x0, y0 + 1, k) + (hash(x0 + 1, y0 + 1, k) - hash(x0, y0 + 1, k)) * fx
        return a + (b - a) * fy
    }

    private fun smooth(t: Double) = t * t * (3 - 2 * t)
}
