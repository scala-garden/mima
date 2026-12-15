object App {
  def main(args: Array[String]): Unit = {
    println(new foo.C().f)
    println(foo.O.finalizeHash(5))
  }
}
