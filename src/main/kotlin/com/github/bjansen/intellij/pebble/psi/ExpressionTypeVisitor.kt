package com.github.bjansen.intellij.pebble.psi

import com.github.bjansen.intellij.pebble.psi.PebbleParserDefinition.Companion.tokens
import com.github.bjansen.intellij.pebble.psi.PebbleReferencesHelper.findMembersByName
import com.github.bjansen.pebble.parser.PebbleLexer
import com.github.bjansen.pebble.parser.PebbleParser
import com.intellij.psi.*
import com.intellij.psi.util.TypeConversionUtil

class ExpressionTypeVisitor : PsiRecursiveElementVisitor(false) {
    var type: PsiType? = null

    override fun visitElement(element: PsiElement) {
        if (isQualifiedExpression(element)) {
            type = typeOfQualifiedExpression(element)
            return
        }

        if (element.node.elementType == PebbleParserDefinition.rules[PebbleParser.RULE_function_call_expression]) {
            type = (element.firstChild as? PebbleIdentifier)?.let { typeOfIdentifier(it) }
            return
        }

        if (element is PebbleIdentifier) {
            type = typeOfIdentifier(element)
            return
        }

        super.visitElement(element)
    }

    private fun isQualifiedExpression(element: PsiElement): Boolean {
        return element.children.any { it.node.elementType == tokens[PebbleLexer.OP_MEMBER] }
    }

    private fun typeOfIdentifier(element: PebbleIdentifier): PsiType? {
        return typeOf(element.reference?.resolve())
    }

    private fun typeOfQualifiedExpression(element: PsiElement): PsiType? {
        val qualifier = element.firstChild ?: return null
        val visitor = ExpressionTypeVisitor()
        qualifier.accept(visitor)
        val qualifierType = visitor.type as? PsiClassType ?: return null
        val memberExpression = element.lastChild ?: return null
        val name = if (memberExpression is PebbleIdentifier) memberExpression.text else memberExpression.firstChild?.text
        val member = findMembersByName(qualifierType.resolve(), name ?: return null).firstOrNull()
        val memberType = typeOf(member) ?: return null
        val result = qualifierType.resolveGenerics()
        val clazz = result.element ?: return memberType
        val declaringClass = (member as? PsiMember)?.containingClass ?: return memberType
        val substitutor = TypeConversionUtil.getSuperClassSubstitutor(declaringClass, clazz, result.substitutor)
        return substitutor.substitute(memberType)
    }

    private fun typeOf(element: PsiElement?): PsiType? {
        if (element is PebbleSetTag) {
            return element.getType()
        } else if (element is PebbleInVariable) {
            return element.getType()
        } else if (element is PebbleComment) {
            return PebbleComment.getImplicitVariable(element)?.type
        } else if (element is PsiMethod) {
            return element.returnType
        } else if (element is PsiVariable) {
            return element.type
        }

        return null
    }
}
