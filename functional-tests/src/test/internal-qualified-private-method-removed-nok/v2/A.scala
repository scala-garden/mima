package foo

object Str {
  @inline final def toBoolean(s: String): Boolean = s == "true"
}
