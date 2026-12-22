package foo

class C {
  private def priv: Int = 1
  private var count: Int = 0

  // a client inlines these, and calls the accessors the compiler emits for priv and count
  inline def f: Int = priv + count
  inline def inc(): Unit = count += 1
}

object O {
  private def avalanche(h: Int): Int = h ^ (h >>> 16)

  inline def finalizeHash(h: Int): Int = avalanche(h)
}

trait T {
  private def tp: Int = 1

  inline def tf: Int = tp
}
