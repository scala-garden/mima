// scalafmt: { maxColumn = 150 }
package com.typesafe.tools.mima.core

import ClassfileConstants._

/** What mima compares by default, and what `reportInternal` adds: everything bytecode outside the
 *  library can link to. Names and flags are those scalac 2.13 and 3.3-3.10 emit, see javap. */
final class ReportInternalSpec extends munit.FunSuite {
  private val Public          = JAVA_ACC_PUBLIC
  private val PublicStatic    = JAVA_ACC_PUBLIC | JAVA_ACC_STATIC
  private val PublicSynthetic = JAVA_ACC_PUBLIC | JAVA_ACC_SYNTHETIC

  // Each row ends with whether mima checks the definition: (by default, with reportInternal).
  // format: off
  method("a plain public method",                       "C",   "f",                       Public)                                           (true,  true)
  method("an extension method",                         "V$",  "f$extension",             Public | JAVA_ACC_FINAL)                          (true,  true)
  method("an inline accessor in a class",               "C",   "foo$C$$inline$priv",      Public | JAVA_ACC_FINAL)                          (false, true)
  method("an inline accessor in an object",             "O$",  "inline$avalanche",        Public | JAVA_ACC_FINAL)                          (false, true)
  method("an inline setter",                            "C",   "foo$C$$inline$count_$eq", Public | JAVA_ACC_FINAL, "(I)V")                  (false, true)
  method("a scalac 2 expanded private name",            "H",   "foo$H$$avalanche",        Public, isPrivate = true)                         (false, true)
  method("a scalac 3 expanded private name",            "H",   "foo$H$$avalanche",        Public)                                           (false, true)
  method("a private[foo] method",                       "C",   "toBooleanImpl",           Public, scopedPrivate = true)                     (false, true)
  method("a scalac 2 lambda body",                      "L$",  "$anonfun$addAll$1",       PublicStatic | JAVA_ACC_FINAL | JAVA_ACC_SYNTHETIC)(false, true)
  method("a scalac 2 trait static implementation",      "T",   "m$",                      PublicStatic | JAVA_ACC_SYNTHETIC)                (false, true)
  method("an outer accessor",                           "C$I", "foo$C$I$$$outer",         PublicSynthetic)                                  (false, true)
  method("a specialized variant",                       "S",   "get$mcI$sp",              Public)                                           (false, true)
  method("a bridge",                                    "C",   "f",                       PublicSynthetic | JAVA_ACC_BRIDGE)                (false, false)
  method("a scalac 3 lambda body, private in bytecode", "L",   "addAll$$anonfun$1",       JAVA_ACC_PRIVATE | JAVA_ACC_STATIC)               (false, false)
  method("a class initializer",                         "C",   "<clinit>",                PublicStatic, "()V")                              (false, false)

  field("a plain public field",              "C",   "x",              "I",                  Public)                           (true,  true)
  field("MODULE$",                           "O$",  "MODULE$",        "Lfoo.O$;",           PublicStatic | JAVA_ACC_FINAL)    (false, true)
  field("a scalac 2 expanded private field", "It$", "foo$It$$_empty", "Ljava.lang.Object;", PublicStatic | JAVA_ACC_FINAL)    (false, true)
  field("a scalac 2 outer field",            "C$I", "$outer",         "Lfoo.C;",            PublicSynthetic | JAVA_ACC_FINAL) (false, true)
  field("a private field",                   "C",   "x",              "I",                  JAVA_ACC_PRIVATE)                 (false, false)
  field("the field of a nested object",      "O$",  "N",              "Lfoo.O$N$;",         PublicStatic | JAVA_ACC_FINAL)    (false, false)

  clazz("a public class",          "C",           Public)                                    (true,  true)
  clazz("an anonymous class",      "Ord$$anon$1", Public | JAVA_ACC_FINAL, local = true)     (false, true)
  clazz("a private[foo] class",    "Impl$",       Public, scopedPrivate = true)              (false, true)
  clazz("a package-private class", "Hidden",      0)                                         (false, false)

  // Filters name these definitions the way the problems print them, `$` and all. A member of a
  // nested class is named Outer#Inner.member, as the suggested filter prints it.
  filtered(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.C.foo$C$$inline$priv"), DirectMissingMethodProblem(meth("C",           "foo$C$$inline$priv", Public)))
  filtered(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.O.inline$*"),           DirectMissingMethodProblem(meth("O$",          "inline$avalanche",   Public)))
  filtered(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.L.$anonfun$addAll$1"),  DirectMissingMethodProblem(meth("L$",          "$anonfun$addAll$1",  PublicStatic)))
  filtered(ProblemFilters.exclude[DirectMissingMethodProblem]("foo.Ord##anon#1.this"),     DirectMissingMethodProblem(meth("Ord$$anon$1", "<init>",             Public, "(Lscala.Function1;)V")))
  filtered(ProblemFilters.exclude[MissingFieldProblem]("foo.It.foo$It$$_empty"),           MissingFieldProblem(fld("It$", "foo$It$$_empty", "Ljava.lang.Object;", PublicStatic)))
  // format: on

  test("a problem names a compiler-generated member as synthetic") {
    assertEquals(
      DirectMissingMethodProblem(meth("C", "foo$C$$inline$priv", Public)).description("new"),
      "synthetic method foo$C$$inline$priv()Int in class foo.C does not have a correspondent in new version"
    )
    assertEquals(
      MissingFieldProblem(fld("It$", "foo$It$$_empty", "Ljava.lang.Object;", PublicStatic)).description("new"),
      "synthetic static field foo$It$$_empty in object foo.It does not have a correspondent in new version"
    )
  }

  private def method(what: String, owner: String, name: String, flags: Int, descriptor: String = "()I", isPrivate: Boolean = false,
      scopedPrivate: Boolean = false)(default: Boolean, internal: Boolean)(implicit loc: munit.Location): Unit =
    checks(what, default, internal) { reportInternal =>
      val m = meth(owner, name, flags, descriptor, reportInternal)
      m._private = isPrivate
      m._scopedPrivate = scopedPrivate
      !m.isSkipped
    }

  private def field(what: String, owner: String, name: String, descriptor: String, flags: Int)(default: Boolean, internal: Boolean)(
      implicit
      loc: munit.Location
  ): Unit =
    checks(what, default, internal)(reportInternal => !fld(owner, name, descriptor, flags, reportInternal).isSkipped)

  private def clazz(what: String, name: String, flags: Int, local: Boolean = false, scopedPrivate: Boolean = false)(default: Boolean,
      internal: Boolean)(implicit loc: munit.Location): Unit =
    checks(what, default, internal) { reportInternal =>
      val c = cls(target(reportInternal), name, flags)
      c._isLocalClass = local
      c._scopedPrivate = scopedPrivate
      c.isChecked
    }

  private def checks(what: String, default: Boolean, internal: Boolean)(isChecked: Boolean => Boolean)(implicit loc: munit.Location): Unit = {
    test(s"by default, mima checks $what: $default")(assertEquals(isChecked(false), default))
    test(s"with reportInternal, mima checks $what: $internal")(assertEquals(isChecked(true), internal))
  }

  private def filtered(filter: ProblemFilter, problem: Problem)(implicit loc: munit.Location): Unit =
    test(s"$filter filters ${problem.matchName.get}")(assertEquals(filter(problem), false))

  /** The package `foo` of a compared artifact; its root carries the setting. */
  private def target(reportInternal: Boolean): PackageInfo = {
    val root = new DefinitionsTargetPackageInfo(new Definitions(ClassPath.base).root, ClassPath.of(Nil), BinaryApiSpec.empty, reportInternal)
    new SyntheticPackageInfo(root, "foo")
  }

  private def cls(pkg: PackageInfo, name: String, flags: Int) = {
    val c = new SyntheticClassInfo(pkg, name)
    c._flags = flags
    c
  }

  private def meth(owner: String, name: String, flags: Int, descriptor: String = "()I", reportInternal: Boolean = true) =
    new MethodInfo(cls(target(reportInternal), owner, Public), name, flags, descriptor)

  private def fld(owner: String, name: String, descriptor: String, flags: Int, reportInternal: Boolean = true) =
    new FieldInfo(cls(target(reportInternal), owner, Public), name, flags, descriptor)
}
