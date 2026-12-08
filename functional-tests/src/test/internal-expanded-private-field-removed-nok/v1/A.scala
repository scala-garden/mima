package foo

object It {
  // Scala 2 makes the field public as foo$It$$_empty, for code that inlines empty
  private[this] val _empty: AnyRef = new Object

  @inline final def empty: AnyRef = _empty
}
