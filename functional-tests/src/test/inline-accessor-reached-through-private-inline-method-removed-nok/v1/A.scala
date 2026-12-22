package foo

object A {
  // a client inlines go, then B.helper, and calls B's accessor inline$secret
  inline def go: Int = B.helper + 1
}

class C {
  private def a: Int = 1

  // a client inlines pub, then priv, and calls foo$C$$inline$a
  inline def pub: Int = priv
  private inline def priv: Int = a
}
