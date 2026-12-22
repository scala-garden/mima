package foo

private[foo] class Impl {
  def run(x: Long): Long = x + 1
}

private[foo] class Elem {
  def run(x: Long): Long = x + 2
}

class C {
  private val impl: Impl        = new Impl
  private val elems: List[Elem] = List(new Elem)

  inline def f(x: Int): Int = impl.run(x).toInt
  inline def g(x: Int): Int = elems.head.run(x).toInt
}
