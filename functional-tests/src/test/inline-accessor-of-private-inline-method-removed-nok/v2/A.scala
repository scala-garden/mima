package foo

class P1 {
  private def p: Int = 5
  def use: Int = p * 2
}

class P2 {
  private def p: Int = 5
  private[foo] def twice: Int = p * 2
}

object Helper {
  def use(p2: P2): Int = p2.twice
}
