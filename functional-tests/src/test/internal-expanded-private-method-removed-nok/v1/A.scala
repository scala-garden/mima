package foo

class H {
  // the companion calls it, so it is public in bytecode, as foo$H$$avalanche
  @noinline private def avalanche(h: Int): Int = h ^ (h >>> 16)

  // a Scala 2 client built with -opt-inline-from inlines it, and calls foo$H$$avalanche
  @inline final def finalizeHash(h: Int): Int = avalanche(h)
}

object H {
  def peek(h: H): Int = h.avalanche(1)
}
