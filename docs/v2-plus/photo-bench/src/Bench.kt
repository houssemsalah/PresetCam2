package com.presetcam.domain.raw
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
object Bench {
  @JvmStatic fun main(a: Array<String>) {
    // a0 = dng root, a1 = out dir, a2 = merged cache ("-" = always merge), rest = scene names
    for (scene in a.drop(3)) {
      val fs = File(a[0], scene).listFiles()!!.filter { it.name.endsWith(".dng") }.sorted().take(8)
      val t0 = System.currentTimeMillis()
      val cache = File(a[2], "$scene.dng"); val meta = File(a[2], "$scene.txt")
      val bytes: ByteArray; val eff: Double
      if (a[2] != "-" && cache.exists()) { bytes = cache.readBytes(); eff = meta.readText().trim().toDouble() }
      else {
        val r = RawMerge.merge(fs[0].readBytes(), fs.drop(1).map { f -> { f.readBytes() } })!!
        bytes = r.bytes; eff = 1.0 + (r.frames - 1) * r.meanWeight
        println("$scene merged ${r.frames} w=${r.meanWeight} x${r.scale}")
        if (a[2] != "-") { cache.writeBytes(bytes); meta.writeText("$eff") }
      }
      val t1 = System.currentTimeMillis()
      val r = RawDevelop.develop(RawDng.parse(bytes)!!, settings(eff))!!
      val t2 = System.currentTimeMillis()
      val im = BufferedImage(r.width, r.height, BufferedImage.TYPE_INT_RGB); im.setRGB(0, 0, r.width, r.height, r.argb, 0, r.width)
      ImageIO.write(im, "png", File(a[1], "$scene.png"))
      println("$scene merge ${t1 - t0} develop ${t2 - t1} ms")
    }
  }
}
