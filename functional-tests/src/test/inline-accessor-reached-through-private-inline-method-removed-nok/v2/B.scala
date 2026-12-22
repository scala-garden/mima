package foo

object B {
  private def secret: Int = 41

  // no longer inline, so no accessor
  private[foo] def helper: Int = secret
}
