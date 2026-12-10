package com.typesafe.tools.mima.core

import scala.reflect.NameTransformer

object MemberInfo {
  val ConstructorName      = "<init>"
  val ClassInitializerName = "<clinit>"
}

sealed abstract class MemberInfo(val owner: ClassInfo, val bytecodeName: String, val flags: Int, val descriptor: String)
    extends InfoLike {
  final var _isDeprecated: Boolean  = false
  final var _signature: Signature   = Signature.none // Includes generics. 'descriptor' is the erased version.
  final var _scopedPrivate: Boolean = false
  final var _private: Boolean       = false

  /** The class's pickle declares no method of this name, so the compiler generated it. */
  final var _absentFromPickle: Boolean = false

  final def signature: Signature = _signature

  def nonAccessible: Boolean

  final def fullName: String          = s"${owner.formattedFullName}.$decodedName"
  final def abstractPrefix            = if (isBytecodeDeferred) "abstract " else ""
  final def scopedPrivatePrefix       = "private[..] "
  final def classPrivatePrefix        = "private "
  final def staticPrefix: String      = if (isBytecodeStatic) "static " else ""
  final def tpe: Type                 = owner.owner.definitions.fromDescriptor(descriptor)
  final def hasSyntheticName: Boolean = decodedName.contains('$')

  final def memberString: String = this match {
    case info: FieldInfo  => info.fieldString
    case info: MethodInfo => info.methodString
  }

  private[mima] def isExternallyAccessible: Boolean = !_scopedPrivate && owner.isExternallyAccessible
}

private[mima] final class FieldInfo(owner: ClassInfo, bytecodeName: String, flags: Int, descriptor: String)
    extends MemberInfo(owner, bytecodeName, flags, descriptor) {
  /** The static field dotty emits per nested object, dropped in 3.10 by scala/scala3#26937.
   *  Nothing reads it: a nested object is reached as `Foo$Bar$.MODULE$`. */
  private[mima] def isNestedObjectField: Boolean = // descriptors are dotted, not slashed
    isBytecodeStatic && owner.isModuleClass && descriptor == s"L${owner.fullName}$bytecodeName$$;"
  def nonAccessible: Boolean = !isBytecodePublic || isBytecodeSynthetic || hasSyntheticName || isNestedObjectField
  def fieldString: String    = s"${staticPrefix}field $decodedName in ${owner.classString}"
  override def toString      = s"field $bytecodeName: $descriptor"
}

private[mima] object MethodInfo {
  final val PublicInBinary = AnnotInfo("scala.annotation.publicInBinary")
}

private[mima] final class MethodInfo(owner: ClassInfo, bytecodeName: String, flags: Int, descriptor: String)
    extends MemberInfo(owner, bytecodeName, flags, descriptor) {
  final var _annotations: List[AnnotInfo] = Nil
  final def annotations: List[AnnotInfo]  = _annotations

  def methodString: String      = s"$shortMethodString in ${owner.classString}"
  def shortMethodString: String = {
    val prefix =
      if (!hasSyntheticName) ""
      else if (isExtensionMethod) "extension "
      else if (isInlineAccessor) "inline accessor "
      else "synthetic "

    val deprecated = if (_isDeprecated) "deprecated " else ""

    val privatePrefix = if (isScopedPrivate) {
      scopedPrivatePrefix
    } else if (isPrivate) {
      classPrivatePrefix
    } else {
      ""
    }

    s"${privatePrefix}${abstractPrefix}$prefix${deprecated}${staticPrefix}method $decodedName$tpe"
  }

  lazy val paramsCount: Int = {
    tpe match {
      case MethodType(paramTypes, _) => paramTypes.length

      case _ => throw new MatchError(s"Failed to get method params, member had type $tpe, not MethodType.")
    }
  }

  assert(descriptor.charAt(0) == '(')
  def parametersDesc: String                  = descriptor.substring(1, descriptor.indexOf(")"))
  def matchesType(other: MethodInfo): Boolean = parametersDesc == other.parametersDesc

  private def isDefaultGetter: Boolean    = decodedName.contains("$default$")
  private def isTraitInit: Boolean        = decodedName == "$init$"
  private def isClassInitializer: Boolean = bytecodeName == MemberInfo.ClassInitializerName
  private def isExtensionMethod: Boolean  = {
    var i = decodedName.length - 1
    while (i >= 0 && Character.isDigit(decodedName.charAt(i)))
      i -= 1
    decodedName.substring(0, i + 1).endsWith("$extension")
  }

  /** A mixin forwarder scalac copies into a class drops the trait method's access:
   *  the bytecode says public where the source says `private[p]`. */
  private def isScopedPrivateMixinForwarder: Boolean =
    _absentFromPickle && owner.allTraits.exists {
      _.methods.get(bytecodeName).exists(m => m.descriptor == descriptor && m.isScopedPrivate)
    }
  /** A static forwarder on a companion class doubles a method of the object, declared or
   *  inherited. It is there for Java clients only, which mima does not protect; Scala clients
   *  call the object's method, which is checked on its own. */
  private def isStaticForwarder: Boolean = isBytecodeStatic && {
    val module = owner.moduleClass
    module != NoClass && (Iterator(module) ++ module.superClassChain.iterator).flatMap(_.methods.get(bytecodeName))
      .exists(m => m.descriptor == descriptor && !m.isBytecodeStatic)
  }

  /** Private in Scala, so no client can call it -- unless it is @publicInBinary (SIP-52): an
   *  inline method outside the scope calls it directly once inlined. */
  def isHiddenByScala: Boolean =
    (isScopedPrivate || isPrivate) && !annotations.contains(MethodInfo.PublicInBinary) && !keptBinaryApi

  private def keptBinaryApi: Boolean = owner.owner.root.binaryApi.keepsMethod(fullName, tpe.toString)

  def nonAccessible: Boolean = {
    !isBytecodePublic || isHiddenByScala || isBytecodeSynthetic || isClassInitializer ||
    isScopedPrivateMixinForwarder || isStaticForwarder ||
    (hasSyntheticName && !(isExtensionMethod || isDefaultGetter || isTraitInit))
  }

  /** A Scala 3 inline accessor: the public method the compiler emits so that an `inline def`
   *  reaches a private member once it is inlined into a client. scalac 3.3 to 3.10 name it
   *  `inline$m` in an object and `p$C$$inline$m` in a class or trait, `inline$m_=` for a setter,
   *  and add `$extension` in a value class. Every client of the `inline def` calls it, as it
   *  calls an `@publicInBinary` member. The static twin a trait gets is left out: only a class
   *  implementing the trait calls it, not inlined code. */
  def isInlineAccessor: Boolean = {
    val name = decodedName
    (name.startsWith("inline$") || name.contains("$$inline$")) && !(isBytecodeStatic && owner.isTraitOrInterface)
  }

  /** Where the name's expanded prefix, `p$C` in `p$C$$m`, ends, or -1 if it has none: the prefix
   *  must name the class, its object, an outer class or a parent. */
  private lazy val expandedPrefixEnd: Int = {
    def from(start: Int): Int = bytecodeName.indexOf("$$", start) match {
      case -1                                                                     => -1
      case i if i > 0 && owner.expandedNamePrefixes(bytecodeName.substring(0, i)) => i
      case i                                                                      => from(i + 1)
    }
    if (bytecodeName.contains("$$")) from(0) else -1
  }

  /** The prefix of an expanded name is a class's name, so it is kept as it is, not decoded:
   *  `scala$util$hashing` is no operator. So is a member that starts with a `$`, which scalac 2
   *  writes for a private operator and scalac 3 for the member of an object. */
  override def decodedName: String =
    if (expandedPrefixEnd < 0) super.decodedName
    else {
      val (prefix, member) = bytecodeName.splitAt(expandedPrefixEnd + 2)
      prefix + (if (member.startsWith("$")) member else NameTransformer.decode(member))
    }

  /** A private member scalac made public under its expanded name, `p$C$$m`, for code outside
   *  the class to call it: the companion, a nested class, and, in Scala 2, a client that inlined
   *  a method of the library with `-opt-inline-from`. scalac 3 writes `p$C$$$m` for a member of
   *  an object. A specialized variant (`p$C$$m$mIc$sp`), a default getter or an extension method
   *  of the member keeps the prefix. A lambda body, an outer accessor or a nested class's name
   *  never has a class's prefix. Left out: an inline accessor, see `isInlineAccessor`; the
   *  helpers scalac 3 emits for the arguments of a super constructor call (`p$C$$D$superArg$1`),
   *  which no Scala 2 code calls; and the static twin a trait gets, which only a class
   *  implementing the trait calls. */
  def isExpandedPrivateName: Boolean = expandedPrefixEnd > 0 && {
    val member = bytecodeName.substring(expandedPrefixEnd + 2).stripPrefix("$")
    member.nonEmpty && !member.startsWith("inline$") && !member.contains("$superArg$") &&
    !(isBytecodeStatic && owner.isTraitOrInterface)
  }

  /** Not part of the API by default, but checked all the same on request, whatever Scala says
   *  of its visibility: scalac 2 pickles an expanded private name as private. */
  private[mima] def isOptedIn: Boolean =
    isBytecodePublic && !isBytecodeSynthetic && !isStaticForwarder && {
      val root = owner.owner.root
      (root.reportInlineAccessors && isInlineAccessor) || (root.reportExpandedNames && isExpandedPrivateName)
    }

  /** Whether mima leaves the method alone. */
  private[mima] def isSkipped: Boolean = nonAccessible && !isOptedIn
  def isScopedPrivate: Boolean         = _scopedPrivate

  def isPrivate: Boolean = _private

  // these two bits are only a method's; the same ones mean something else on a field
  def isBytecodeBridge: Boolean  = ClassfileParser.isBridge(flags)
  def isBytecodeVarargs: Boolean = ClassfileParser.isVarargs(flags)

  override def toString = s"def $bytecodeName: $descriptor"
}
