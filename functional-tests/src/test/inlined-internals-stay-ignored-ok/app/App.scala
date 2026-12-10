object App {
  def main(args: Array[String]): Unit = {
    println(foo.L.addAll(List(1, 2)))
    println(foo.It.empty)
    println(foo.Ord.by(x => -x).compare(1, 2))
    println(foo.Str.toBoolean("true"))
    println(foo.Str.take(1))
  }
}
