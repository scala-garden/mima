package foo

object Sorting {
  // reworked without a specialized helper, as when scala3 made Sorting.mergeSort an inline def
  @inline final def stableSort[T](a: Array[T], ord: Ordering[T]): Unit =
    if (a.length > 1 && ord.gt(a(0), a(1))) { val t = a(0); a(0) = a(1); a(1) = t }
}
