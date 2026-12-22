package foo

class P1 {
  private def p: Int = 5
  // the accessor foo$P1$$inline$p is public, but only P1 inlines twice
  private inline def twice: Int = p * 2
  def use: Int = twice
}

class P2 {
  private def p: Int = 5
  // only code in foo inlines twice, and calls the accessor foo$P2$$inline$p
  private[foo] inline def twice: Int = p * 2
}

object Helper {
  def use(p2: P2): Int = p2.twice
}
