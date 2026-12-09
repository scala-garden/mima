package com.typesafe.tools.mima.core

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

  /** No client compiled from Scala source can call it: mima's default view of the API. */
  def nonAccessible: Boolean

  /** No bytecode outside the class can link to it, whatever Scala says of it. Scala-private
   *  definitions and compiler-generated `$` names are linkable when public in bytecode: a Scala 3
   *  inline accessor (`C$$inline$m`) is called by every client that inlined the inline method,
   *  and a Scala 2 client built with `-opt-inline-from` calls expanded private names
   *  (`p$C$$m`), lambda bodies (`$anonfun$m$1`) and the like from the code it inlined. */
  private[mima] def nonLinkable: Boolean

  /** Whether mima skips it: under `reportInternal` what no bytecode can link to, else what no
   *  Scala source can call. */
  private[mima] final def isSkipped: Boolean = if (reportsInternal) nonLinkable else nonAccessible

  private[mima] final def reportsInternal: Boolean = owner.owner.root.reportInternal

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
   *  Nothing reads it: a nested object is reached as `Foo$Bar$.MODULE$`. When the object is
   *  private and its companion class uses it, the field has the expanded name `p$Foo$$$Bar`. */
  private[mima] def isNestedObjectField: Boolean = isBytecodeStatic && owner.isModuleClass && {
    val expandedPrefix = owner.fullName.replace('.', '$') + "$$"
    val objectName     =
      if (bytecodeName.startsWith(expandedPrefix)) bytecodeName.substring(expandedPrefix.length) else bytecodeName
    descriptor == s"L${owner.fullName}$objectName$$;" // descriptors are dotted, not slashed
  }
  def nonAccessible: Boolean = !isBytecodePublic || isBytecodeSynthetic || hasSyntheticName || isNestedObjectField
  def nonLinkable: Boolean   = !isBytecodePublic || isNestedObjectField
  def fieldString: String    = {
    val prefix = if (hasSyntheticName) "synthetic " else ""
    s"$prefix${staticPrefix}field $decodedName in ${owner.classString}"
  }
  override def toString = s"field $bytecodeName: $descriptor"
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
    val prefix = if (hasSyntheticName) if (isExtensionMethod) "extension " else "synthetic " else ""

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

  /** A bridge is left out: a client links to the method it overrides or to the one it forwards
   *  to, and both are checked. */
  def nonLinkable: Boolean     = !isBytecodePublic || isBytecodeBridge || isClassInitializer || isStaticForwarder
  def isScopedPrivate: Boolean = _scopedPrivate

  def isPrivate: Boolean = _private

  // these two bits are only a method's; the same ones mean something else on a field
  def isBytecodeBridge: Boolean  = ClassfileParser.isBridge(flags)
  def isBytecodeVarargs: Boolean = ClassfileParser.isVarargs(flags)

  override def toString = s"def $bytecodeName: $descriptor"
}
