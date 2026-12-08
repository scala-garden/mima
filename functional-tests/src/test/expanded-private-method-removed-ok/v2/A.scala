package foo

class H {
  // renamed: foo$H$$avalanche is gone, as when scala3 turned MurmurHash3's into an inline accessor
  @noinline private def mix(h: Int): Int = h ^ (h >>> 16)

  @inline final def finalizeHash(h: Int): Int = mix(h)
}

object H {
  def peek(h: H): Int = h.mix(1)
}
