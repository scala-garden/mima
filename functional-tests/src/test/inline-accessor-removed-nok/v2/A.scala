package foo

class C {
  private def priv: Int = 1
  private var count: Int = 0

  // no longer inline, so no accessors
  def f: Int = priv + count
  def inc(): Unit = count += 1
}

object O {
  private def avalanche(h: Int): Int = h ^ (h >>> 16)

  def finalizeHash(h: Int): Int = avalanche(h)
}

trait T {
  private def tp: Int = 1

  def tf: Int = tp
}
