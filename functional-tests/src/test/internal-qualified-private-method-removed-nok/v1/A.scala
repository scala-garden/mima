package foo

object Str {
  // private[foo] in Scala, public in bytecode, and an inlined toBoolean calls it
  @noinline private[foo] def toBooleanImpl(s: String): Boolean = s == "true"

  @inline final def toBoolean(s: String): Boolean = toBooleanImpl(s)
}
