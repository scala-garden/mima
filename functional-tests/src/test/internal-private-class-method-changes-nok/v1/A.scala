package foo

private[foo] object Impl {
  @noinline def take(x: Int, o: Ordering[Int]): Int = o.max(x, 0)
}

object Pub {
  // an inlined take calls Impl$.take, public in bytecode
  @inline final def take(x: Int): Int = Impl.take(x, Ordering.Int)
}
