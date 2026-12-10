// scalafmt: { maxColumn = 150 }
package com.typesafe.tools.mima.core

import ClassfileConstants._

/** Which methods mima checks by default, and which each opt-in adds. Names and flags are those
 *  scalac 2.13 and 3.3 to 3.10 emit, see javap. */
final class OptInMembersSpec extends munit.FunSuite {
  private val Public      = JAVA_ACC_PUBLIC
  private val PublicFinal = JAVA_ACC_PUBLIC | JAVA_ACC_FINAL

  // Each row ends with whether mima checks the method: (by default, with reportInlineAccessors, with reportExpandedNames).
  // format: off
  method("a plain public method",                    "C",   "f",                          Public)                                       (true,  true,  true)
  method("an inline accessor in a class",            "C",   "foo$C$$inline$priv",         PublicFinal)                                  (false, true,  false)
  method("an inline accessor in an object",          "O$",  "inline$avalanche",           PublicFinal)                                  (false, true,  false)
  method("an inline setter",                         "C",   "foo$C$$inline$count_$eq",    PublicFinal, "(I)V")                          (false, true,  false)
  method("an inline accessor of a private[foo] def", "C",   "foo$C$$inline$qp",           Public)                                       (false, true,  false)
  method("an inline accessor in a trait",            "T",   "foo$T$$inline$tp",           Public, inTrait = true)                       (false, true,  false)
  method("the static twin of a trait's accessor",    "T",   "foo$T$$inline$tp$",          Public | JAVA_ACC_STATIC, "(Lfoo.T;)I", inTrait = true)(false, false, false)
  method("an inline accessor in a value class",      "V$",  "inline$vp$extension",        PublicFinal, "(I)I")                          (true,  true,  true)
  method("an inline accessor, private in bytecode",  "C",   "foo$C$$inline$priv",         JAVA_ACC_PRIVATE)                             (false, false, false)
  method("a scalac 2 expanded name, private in the pickle", "H", "foo$H$$avalanche",      Public, isPrivate = true)                     (false, false, true)
  method("a scalac 3 expanded name",                 "H",   "foo$H$$avalanche",           Public)                                       (false, false, true)
  method("a scalac 3 expanded name in an object",    "O$",  "foo$O$$$avalanche",          Public)                                       (false, false, true)
  method("a scalac 2 expanded name in an object",    "S$",  "foo$S$$mergeSort",           Public)                                       (false, false, true)
  method("a specialized expanded name",              "S$",  "foo$S$$mergeSort$mIc$sp",    Public)                                       (false, false, true)
  method("the default getter of an expanded name",   "S$",  "foo$S$$mergeSort$default$5", Public)                                       (true,  true,  true)
  method("a super constructor argument helper",       "C",   "foo$C$$D$superArg$1",       Public)                                       (false, false, false)
  method("the static twin of a trait's expanded name", "T", "foo$T$$tp$",                Public | JAVA_ACC_STATIC, "(Lfoo.T;)I", inTrait = true)(false, false, false)
  method("an expanded name in a trait",              "T",   "foo$T$$tp",                  Public, inTrait = true)                       (false, false, true)
  method("a name expanded for another class",        "H",   "foo$X$$avalanche",           Public)                                       (false, false, false)
  method("an expanded name, private in bytecode",    "H",   "foo$H$$avalanche",           JAVA_ACC_PRIVATE)                             (false, false, false)
  method("an outer accessor",                        "C$I", "foo$C$I$$$outer",            Public | JAVA_ACC_SYNTHETIC)                  (false, false, false)
  method("a scalac 2 lambda body",                   "L$",  "$anonfun$addAll$1",          Public | JAVA_ACC_STATIC | JAVA_ACC_SYNTHETIC)(false, false, false)
  method("a lambda body named like scalac 3's",      "L",   "addAll$$anonfun$1",          Public | JAVA_ACC_STATIC)                     (false, false, false)
  method("a specialized variant of a public method", "S",   "get$mcI$sp",                 Public)                                       (false, false, false)
  method("a private[foo] method",                    "C",   "toBooleanImpl",              Public, scopedPrivate = true)                 (false, false, false)
  // format: on

  test("a problem names an inline accessor as such, and a filter matches it by name") {
    val problem = DirectMissingMethodProblem(meth("C", "foo$C$$inline$priv", PublicFinal, inlineAccessors = true))
    assertEquals(
      problem.description("new"),
      "inline accessor method foo$C$$inline$priv()Int in class foo.C does not have a correspondent in new version")
    assertEquals(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.C.foo$C$$inline$priv").apply(problem), false)
    assertEquals(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.C.*$inline$*").apply(problem), false)
  }

  test("a filter matches an expanded private name by name") {
    val problem = DirectMissingMethodProblem(meth("S$", "foo$S$$mergeSort$mIc$sp", Public, expandedNames = true))
    assertEquals(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.S.foo$S$$mergeSort$mIc$sp").apply(problem), false)
    assertEquals(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.S.foo$S$$mergeSort*").apply(problem), false)
  }

  test("an expanded name keeps its prefix as it is, and decodes the member") {
    assertEquals(meth("hashing$H", "foo$hashing$H$$avalanche", Public).decodedName, "foo$hashing$H$$avalanche") // class foo.hashing$H
    assertEquals(meth("H", "foo$H$$x_$eq", Public).decodedName, "foo$H$$x_=")
    assertEquals(meth("O$", "foo$O$$$plus", Public).decodedName, "foo$O$$$plus")
    assertEquals(meth("H", "foo$hashing$X$$avalanche", Public).decodedName, "foo#ing$X$$avalanche") // no class's prefix
  }

  private def method(what: String, owner: String, name: String, flags: Int, descriptor: String = "()I", inTrait: Boolean = false,
      isPrivate: Boolean = false, scopedPrivate: Boolean = false)(default: Boolean, inlineAccessors: Boolean, expandedNames: Boolean)(implicit
      loc: munit.Location): Unit = {
    def isChecked(inlineAccessors: Boolean, expandedNames: Boolean) = {
      val m = meth(owner, name, flags, descriptor, inTrait, inlineAccessors, expandedNames)
      m._private = isPrivate
      m._scopedPrivate = scopedPrivate
      !m.isSkipped
    }
    test(s"by default, mima checks $what: $default")(assertEquals(isChecked(false, false), default))
    test(s"with reportInlineAccessors, mima checks $what: $inlineAccessors")(assertEquals(isChecked(true, false), inlineAccessors))
    test(s"with reportExpandedNames, mima checks $what: $expandedNames")(assertEquals(isChecked(false, true), expandedNames))
  }

  /** A method of class `owner` in package `foo` of a compared artifact, whose root carries the opt-ins. */
  private def meth(owner: String, name: String, flags: Int, descriptor: String = "()I", inTrait: Boolean = false,
      inlineAccessors: Boolean = false, expandedNames: Boolean = false) = {
    val root = new DefinitionsTargetPackageInfo(
      new Definitions(ClassPath.base).root,
      ClassPath.of(Nil),
      BinaryApiSpec.empty,
      inlineAccessors,
      expandedNames)
    val clazz = new SyntheticClassInfo(new SyntheticPackageInfo(root, "foo"), owner)
    clazz._flags = if (inTrait) Public | JAVA_ACC_INTERFACE | JAVA_ACC_ABSTRACT else Public
    new MethodInfo(clazz, name, flags, descriptor)
  }
}
