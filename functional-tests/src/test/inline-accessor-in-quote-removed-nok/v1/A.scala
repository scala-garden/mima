package foo

import scala.quoted.*

object M {
  private def secret: Int = 1

  inline def m: Int = ${ impl }

  // the macro splices this quote into the client, which then calls the accessor inline$secret
  def impl(using Quotes): Expr[Int] = '{ secret + 1 }
}
