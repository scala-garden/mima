// scalafmt: { maxColumn = 150, align.preset = some }
package com.typesafe.tools.mima.lib

import java.io.File

import com.typesafe.tools.mima.core._
import com.typesafe.tools.mima.core.util.log.{ ConsoleLogging, Logging }
import com.typesafe.tools.mima.lib.analyze.Analyzer

final class MiMaLib(cp: Seq[File], log: Logging = ConsoleLogging, binaryApi: BinaryApiSpec = BinaryApiSpec.empty) {
  def this(cp: Seq[File], log: Logging) = this(cp, log, BinaryApiSpec.empty)

  def unusedBinaryApi: Seq[BinaryApiEntry] = binaryApi.unused

  private val classpath = ClassPath.of(cp.flatMap(ClassPath.fromJarOrDir(_)) :+ ClassPath.base)

  private def createPackage(dirOrJar: File, reportInternal: Boolean): PackageInfo = {
    ClassPath.fromJarOrDir(dirOrJar).fold(createEmptyPackage(dirOrJar)) { cp =>
      val defs = new Definitions(ClassPath.of(List(cp, classpath)))
      val pkg = new DefinitionsTargetPackageInfo(defs.root, cp, binaryApi, reportInternal)
      for (pkgName <- cp.packages(ClassPath.RootPackage)) {
        pkg.packages(pkgName) = new ConcretePackageInfo(pkg, cp, pkgName, defs)
      }
      log.debug(s"adding packages from $dirOrJar: ${pkg.packages.keys.mkString(", ")}")
      pkg
    }
  }

  private def createEmptyPackage(missingDirOrJar: File): PackageInfo = {
    log.debug(s"not a directory or jar file: $missingDirOrJar.  This is normal for POM-only modules.  Proceeding with empty set of packages.")
    val defs = new Definitions(classpath)
    new DefinitionsTargetPackageInfo(defs.root, ClassPath.of(Nil), binaryApi)
  }

  private def traversePackages(oldpkg: PackageInfo, newpkg: PackageInfo, excludeAnnots: List[AnnotInfo]): List[Problem] = {
    log.verbose(s"traversing $oldpkg")
    Analyzer.analyze(oldpkg, newpkg, log, excludeAnnots) ++ oldpkg.packages.values.toSeq.sortBy(_.name).flatMap { p =>
      val q = newpkg.packages.getOrElse(p.name, NoPackageInfo)
      traversePackages(p, q, excludeAnnots)
    }
  }

  /** Return a list of problems for the two versions of the library. */
  def collectProblems(oldJarOrDir: File, newJarOrDir: File, excludeAnnots: List[String]): List[Problem] =
    collectProblems(oldJarOrDir, newJarOrDir, excludeAnnots, forwards = false)

  /** `forwards` says that `newJarOrDir` is the earlier release, as when checking forward
   *  compatibility. What mima will stop checking from the later version on is left out then:
   *  the earlier version has nothing to say about it. */
  def collectProblems(oldJarOrDir: File, newJarOrDir: File, excludeAnnots: List[String], forwards: Boolean): List[Problem] =
    collectProblems(oldJarOrDir, newJarOrDir, excludeAnnots, forwards, reportInternal = false)

  /** `reportInternal` checks everything bytecode outside the library can link to, not only what
   *  Scala source can call: definitions Scala keeps `private` or `private[p]`, local and anonymous
   *  classes, and members with compiler-generated `$` names -- Scala 3 inline accessors, expanded
   *  private names, lambda bodies, outer accessors, specialized variants. Clients link to them
   *  when they inline code from the library: any Scala 3 client of an `inline` method that uses a
   *  private member, and Scala 2 clients built with `-opt-inline-from`. Most changes to them break
   *  nobody, so it is meant for libraries that must stay linkable from such code, like the
   *  standard library. */
  def collectProblems(oldJarOrDir: File, newJarOrDir: File, excludeAnnots: List[String], forwards: Boolean,
      reportInternal: Boolean): List[Problem] = {
    val oldPackage = createPackage(oldJarOrDir, reportInternal)
    val newPackage = createPackage(newJarOrDir, reportInternal)
    log.debug(s"[old version in: ${oldPackage.definitions}]")
    log.debug(s"[new version in: ${newPackage.definitions}]")
    log.debug(s"classpath: ${classpath.asClassPathString}")
    val problems = traversePackages(oldPackage, newPackage, excludeAnnots.map(AnnotInfo(_)))
    if (forwards) problems.filterNot(_.isInstanceOf[StopsCheckingProblem]) else problems
  }
}
