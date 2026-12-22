package foo

object A {
  inline def go: Int = B.helper + 1
}

class C {
  private def a: Int = 1

  def pub: Int = priv
  private def priv: Int = a
}
