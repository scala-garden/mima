package foo

class H {
  // the companion calls it, so it is public in bytecode, as foo$H$$firsts(List)List
  @noinline private def firsts[A](xs: List[List[A]]): List[A] = xs.map(_.head)

  // a Scala 2 client built with -opt-inline-from inlines it, and calls foo$H$$firsts
  @inline final def heads[A](xs: List[List[A]]): List[A] = firsts(xs)
}

object H {
  def peek(h: H): List[Int] = h.firsts(List(List(1)))
}
