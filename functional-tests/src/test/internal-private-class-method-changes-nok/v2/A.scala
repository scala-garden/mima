package foo

private[foo] object Impl {
  def take(x: Int): Int = math.max(x, 0)
}

object Pub {
  @inline final def take(x: Int): Int = Impl.take(x)
}
