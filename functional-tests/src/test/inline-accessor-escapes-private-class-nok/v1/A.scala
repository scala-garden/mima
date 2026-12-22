package foo

private[foo] class Impl {
  def run(x: Int): Int = x + 1
}

private[foo] class Elem {
  def run(x: Int): Int = x + 2
}

class C {
  private val impl: Impl        = new Impl
  private val elems: List[Elem] = List(new Elem)

  // a client inlines these: it gets an Impl or an Elem through an accessor, and calls run itself
  inline def f(x: Int): Int = impl.run(x)
  inline def g(x: Int): Int = elems.head.run(x)
}
