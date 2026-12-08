package foo

class C {
  private def priv: Long = 1L

  inline def f: Int = priv.toInt
}

object O {
  private def avalanche(h: Long): Long = h ^ (h >>> 16)

  inline def finalizeHash(h: Int): Int = avalanche(h.toLong).toInt
}
