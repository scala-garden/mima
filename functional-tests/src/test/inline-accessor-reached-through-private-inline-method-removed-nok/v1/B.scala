package foo

object B {
  private def secret: Int = 41

  private[foo] inline def helper: Int = secret
}
