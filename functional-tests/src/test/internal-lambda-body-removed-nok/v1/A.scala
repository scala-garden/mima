package foo

object L {
  // Scala 2 emits the lambda body as public static $anonfun$addAll$1, which an inlined addAll calls
  @inline final def addAll(xs: List[Int]): List[Int] = xs.map(x => x + 1)
}
