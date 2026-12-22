package foo

import scala.quoted.*

object M {
  private def secret: Int = 1

  inline def m: Int = ${ impl }

  def impl(using Quotes): Expr[Int] = '{ 2 }
}
