package foo

object Ord {
  // an inlined by instantiates Ord$$anon$1 itself
  @inline final def by(f: Int => Int): Ordering[Int] = new Ordering[Int] {
    def compare(a: Int, b: Int): Int = Integer.compare(f(a), f(b))
  }
}
