package foo

class C {
  // only the generic signature changes: the accessor keeps its descriptor, (List)List
  private def firsts[A](xs: List[Seq[A]]): List[A] = xs.map(_.head)

  inline def heads[A](xs: List[List[A]]): List[A] = firsts(xs)
}
