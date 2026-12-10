package foo

class H {
  // unchanged, and public as foo$H$$kept in both versions
  @noinline private def kept(h: Int): Int = h + 1

  // renamed: foo$H$$avalanche is gone, as when scala3 turned MurmurHash3's into an inline accessor
  @noinline private def mix(h: Int): Int = h ^ (h >>> 16)

  @inline final def finalizeHash(h: Int): Int = mix(h)
}

object H {
  def keep(h: H): Int = h.kept(1)
  def peek(h: H): Int = h.mix(1)
}
