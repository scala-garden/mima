object App {
  def main(args: Array[String]): Unit = {
    val c = new foo.C
    c.inc()
    println(c.f)
    println(foo.O.finalizeHash(5))
  }
}
