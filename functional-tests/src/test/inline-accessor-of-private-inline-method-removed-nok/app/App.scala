object App {
  def main(args: Array[String]): Unit = {
    println(new foo.P1().use)
    println(foo.Helper.use(new foo.P2))
  }
}
