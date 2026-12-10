package foo

// What else Scala 2 code inlined from a library calls. Neither opt-in reports these: they are not
// inline accessors, and not expanded private methods.
object L {
  // a lambda body, public static $anonfun$addAll$1 in Scala 2
  @inline final def addAll(xs: List[Int]): List[Int] = xs.map(x => x + 1)
}

object It {
  // a field under an expanded name, public as foo$It$$_empty in Scala 2
  private[this] val _empty: AnyRef = new Object

  @inline final def empty: AnyRef = _empty
}

object Ord {
  // an anonymous class, whose constructor an inlined by calls
  @inline final def by(f: Int => Int): Ordering[Int] = new Ordering[Int] {
    def compare(a: Int, b: Int): Int = Integer.compare(f(a), f(b))
  }
}

private[foo] object Impl {
  // a method of a Scala-private class
  @noinline def take(x: Int, o: Ordering[Int]): Int = o.max(x, 0)
}

object Str {
  // a Scala-private method under its own name
  @noinline private[foo] def toBooleanImpl(s: String): Boolean = s == "true"

  @inline final def toBoolean(s: String): Boolean = toBooleanImpl(s)
  @inline final def take(x: Int): Int = Impl.take(x, Ordering.Int)
}
