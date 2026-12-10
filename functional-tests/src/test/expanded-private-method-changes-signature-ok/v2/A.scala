package foo

class H {
  // only the generic signature changes: foo$H$$firsts keeps its descriptor, (List)List
  @noinline private def firsts[A](xs: List[Seq[A]]): List[A] = xs.map(_.head)

  @inline final def heads[A](xs: List[List[A]]): List[A] = firsts(xs)
}

object H {
  def peek(h: H): List[Int] = h.firsts(List(List(1)))
}
