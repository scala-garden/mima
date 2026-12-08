package foo

object Ord {
  @inline final def by(f: Int => Int): Ordering[Int] = byWith(f, 0)

  @inline final def byWith(f: Int => Int, offset: Int): Ordering[Int] = new Ordering[Int] {
    def compare(a: Int, b: Int): Int = Integer.compare(f(a) + offset, f(b) + offset)
  }
}
