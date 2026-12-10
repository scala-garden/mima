object App {
  def main(args: Array[String]): Unit = {
    val a = Array(2, 1)
    foo.Sorting.stableSort(a, Ordering.Int)
    println(a.toList)
  }
}
