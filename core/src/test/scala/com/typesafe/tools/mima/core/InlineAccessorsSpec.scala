// scalafmt: { maxColumn = 150 }
package com.typesafe.tools.mima.core

import ClassfileConstants._

/** Which inline accessors, and look-alikes, mima checks. Names and flags are those scalac 3.3 to
 *  3.10 emit, see javap. */
final class InlineAccessorsSpec extends munit.FunSuite {
  private val Public      = JAVA_ACC_PUBLIC
  private val PublicFinal = JAVA_ACC_PUBLIC | JAVA_ACC_FINAL

  // Each row ends with whether mima checks the method.
  // format: off
  method("a plain public method",                    "C",    "f",                       Public)                                                 (true)
  method("an inline accessor in a class",            "C",    "foo$C$$inline$priv",      PublicFinal)                                            (true)
  method("an inline accessor in an object",          "O$",   "inline$avalanche",        PublicFinal)                                            (true)
  method("an inline setter",                         "C",    "foo$C$$inline$count_$eq", PublicFinal, "(I)V")                                    (true)
  method("an inline accessor of a private[foo] def", "C",    "foo$C$$inline$qp",        Public)                                                 (true)
  method("an inline accessor in a nested class",     "C$In", "foo$C$In$$inline$z",      PublicFinal)                                            (true)
  method("an inline accessor of a protected member", "C",    "foo$C$$inline$pr",        Public)                                                 (true)
  method("an accessor of another class's member",    "C",    "inline$q$i1",             Public, "(Lfoo/D;)I")                                   (true)
  method("an inline accessor in a trait",            "T",    "foo$T$$inline$tp",        Public, inTrait = true)                                 (true)
  method("the static twin of a trait's accessor",    "T",    "foo$T$$inline$tp$",       Public | JAVA_ACC_STATIC, "(Lfoo/T;)I", inTrait = true) (false)
  method("an inline accessor in a value class",      "V$",   "inline$vp$extension",     PublicFinal, "(I)I")                                    (true)
  method("an inline accessor, private in bytecode",  "C",    "foo$C$$inline$priv",      JAVA_ACC_PRIVATE)                                       (false)
  method("an expanded private name",                 "H",    "foo$H$$avalanche",        Public)                                                 (false)
  method("a lambda body",                            "L$",   "$anonfun$addAll$1",       Public | JAVA_ACC_STATIC | JAVA_ACC_SYNTHETIC)          (false)
  // format: on

  test("a problem names an inline accessor as such, and a filter matches it by name") {
    val problem = DirectMissingMethodProblem(meth("C", "foo$C$$inline$priv", PublicFinal))
    assertEquals(
      problem.description("new"),
      "inline accessor method foo$C$$inline$priv()Int in class foo.C does not have a correspondent in new version")
    assertEquals(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.C.foo$C$$inline$priv").apply(problem), false)
    assertEquals(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.C.*$inline$*").apply(problem), false)
  }

  private def method(what: String, owner: String, name: String, flags: Int, descriptor: String = "()I", inTrait: Boolean = false)(
      checked: Boolean)(implicit loc: munit.Location): Unit =
    test(s"mima checks $what: $checked")(assertEquals(!meth(owner, name, flags, descriptor, inTrait).nonAccessible, checked))

  /** A method of class `owner` in package `foo` of a compared artifact. */
  private def meth(owner: String, name: String, flags: Int, descriptor: String = "()I", inTrait: Boolean = false) = {
    val root  = new DefinitionsTargetPackageInfo(new Definitions(ClassPath.base).root, ClassPath.of(Nil))
    val clazz = new SyntheticClassInfo(new SyntheticPackageInfo(root, "foo"), owner)
    clazz._flags = if (inTrait) Public | JAVA_ACC_INTERFACE | JAVA_ACC_ABSTRACT else Public
    new MethodInfo(clazz, name, flags, descriptor)
  }
}
