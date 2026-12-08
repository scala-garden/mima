package foo

object It {
  private object Empty

  @inline final def empty: AnyRef = Empty
}
