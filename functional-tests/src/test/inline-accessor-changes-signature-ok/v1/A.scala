package foo

class C {
  private def firsts[A](xs: List[List[A]]): List[A] = xs.map(_.head)

  // a client inlines it, and calls the accessor foo$C$$inline$firsts(List)List
  inline def heads[A](xs: List[List[A]]): List[A] = firsts(xs)
}
