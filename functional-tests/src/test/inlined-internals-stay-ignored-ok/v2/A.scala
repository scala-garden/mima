package foo

object L {
  final def addAll(xs: List[Int]): List[Int] = xs match {
    case h :: t => (h + 1) :: addAll(t)
    case Nil    => Nil
  }
}

object It {
  private object Empty

  @inline final def empty: AnyRef = Empty
}

object Ord {
  @inline final def by(f: Int => Int): Ordering[Int] = byWith(f, 0)

  @inline final def byWith(f: Int => Int, offset: Int): Ordering[Int] = new Ordering[Int] {
    def compare(a: Int, b: Int): Int = Integer.compare(f(a) + offset, f(b) + offset)
  }
}

private[foo] object Impl {
  @noinline def take(x: Int): Int = math.max(x, 0)
}

object Str {
  @inline final def toBoolean(s: String): Boolean = s == "true"
  @inline final def take(x: Int): Int = Impl.take(x)
}
