package foo

object Sorting {
  // public as foo$Sorting$$mergeSort, and in Scala 2 also as the variant foo$Sorting$$mergeSort$mIc$sp,
  // which an inlined stableSort calls for an Array[Int], as Scala 2 code inlining scala.util.Sorting does
  @noinline private def mergeSort[@specialized(Int) T](a: Array[T], ord: Ordering[T]): Unit =
    if (a.length > 1 && ord.gt(a(0), a(1))) { val t = a(0); a(0) = a(1); a(1) = t }

  @inline final def stableSort[T](a: Array[T], ord: Ordering[T]): Unit = a match {
    case ai: Array[Int] => mergeSort(ai, ord.asInstanceOf[Ordering[Int]])
    case _              => mergeSort(a, ord)
  }
}
