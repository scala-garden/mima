package foo

object L {
  final def addAll(xs: List[Int]): List[Int] = xs match {
    case h :: t => (h + 1) :: addAll(t)
    case Nil    => Nil
  }
}
