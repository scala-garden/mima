package foo

class C {
  private def priv: Int = 1

  inline def f: Int = priv
}

object O {
  private def avalanche(h: Int): Int = h ^ (h >>> 16)

  inline def finalizeHash(h: Int): Int = avalanche(h)
}
