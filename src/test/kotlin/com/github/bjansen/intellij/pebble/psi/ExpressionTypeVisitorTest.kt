package com.github.bjansen.intellij.pebble.psi

import com.github.bjansen.intellij.pebble.lang.PebbleFileType
import com.github.bjansen.pebble.parser.PebbleParser
import com.intellij.openapi.util.Condition
import com.intellij.psi.PsiElement
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase
import junit.framework.TestCase
import java.io.File

class ExpressionTypeVisitorTest : LightJavaCodeInsightFixtureTestCase() {

    override fun getTestDataPath() = "src/test/resources/psi/ExpressionTypeVisitor"

    fun test_evaluate_type_of_implicit_variable() {
        myFixture.configureByFile("implicitVariables.peb")

        val expression = findExpression(58)
        val visitor = ExpressionTypeVisitor()

        visitor.visitElement(expression!!)
        assertEquals("java.lang.String", visitor.type?.canonicalText)

        visitor.visitElement(findExpression(140)!!)
        assertEquals("java.util.List<java.lang.String>", visitor.type?.canonicalText)
    }

    fun test_evaluate_type_of_for_implicit_var() {
        myFixture.configureByFile("forImplicitVar.peb")
        myFixture.addClass(File("src/test/resources/psi/ExpressionTypeVisitor/List.java").readText(Charsets.UTF_8))

        val visitor = ExpressionTypeVisitor()

        val expr = findExpression(85)

        if (expr != null) {
            val inExpression = expr.firstChild
            val inExpressionRhs = inExpression.lastChild
            visitor.visitElement(inExpressionRhs)
            assertEquals("pebble.tests.List<java.lang.String>", visitor.type?.canonicalText)
        } else {
            TestCase.fail("Expected an expression at given offset")
        }
    }

    fun test_evaluate_type_of_for_implicit_qualified_var() {
        myFixture.addClass("package java.util; public interface Iterator<E> {}")
        myFixture.configureByFile("forImplicitVar.peb")
        myFixture.addClass(File("src/test/resources/psi/ExpressionTypeVisitor/List.java").readText(Charsets.UTF_8))

        val visitor = ExpressionTypeVisitor()

        val expr = findExpression(155)

        if (expr != null) {
            val inExpression = expr.firstChild
            val inExpressionRhs = inExpression.lastChild
            visitor.visitElement(inExpressionRhs)

            assertEquals("java.util.Iterator<java.lang.String>", visitor.type?.canonicalText)
        } else {
            TestCase.fail("Expected an expression at given offset")
        }
    }

    fun test_evaluate_type_of_method_call() {
        myFixture.configureByFile("methodCall.peb")
        myFixture.addClass(File("src/test/resources/completion/identifiers/MyClass.java").readText(Charsets.UTF_8))

        val visitor = ExpressionTypeVisitor()

        visitor.visitElement(findExpression(64)!!)
        assertEquals("String", visitor.type?.canonicalText)

        visitor.visitElement(findExpression(84)!!)
        assertEquals("boolean", visitor.type?.canonicalText)
    }

    fun test_set_variable_inherits_method_return_type() {
        assertTemplateType("""
            {% set something = model.method() %}
            {{ <caret>something }}
        """, "pebble.tests.Result")
    }

    fun test_chained_set_variables_keep_method_return_type_with_arguments() {
        assertTemplateType("""
            {% set first = model.method(model) %}
            {% set second = first %}
            {{ <caret>second }}
        """, "pebble.tests.Result")
    }

    fun test_set_variable_supports_chained_method_calls() {
        assertTemplateType("""
            {% set something = model.method().next() %}
            {{ <caret>something }}
        """, "pebble.tests.Model")
    }

    fun test_for_variable_inherits_model_collection_element_type() {
        assertTemplateType("""
            {% for something in list %}
                {{ <caret>something }}
            {% endfor %}
        """, "pebble.tests.Result")
    }

    fun test_set_variable_inherits_loop_element_type() {
        assertTemplateType("""
            {% for item in list %}
                {% set something = item %}
                {{ <caret>something }}
            {% endfor %}
        """, "pebble.tests.Result")
    }

    fun test_for_variable_inherits_set_method_collection_element_type() {
        assertTemplateType("""
            {% set values = model.results() %}
            {% for something in values %}
                {{ <caret>something }}
            {% endfor %}
        """, "pebble.tests.Result")
    }

    fun test_generic_method_return_type_is_substituted() {
        assertTemplateType("""
            {% set something = list.first() %}
            {{ <caret>something }}
        """, "pebble.tests.Result")
    }

    fun test_chained_generic_method_return_type_is_substituted() {
        assertTemplateType("""
            {% set something = list.slice(0, 1).first() %}
            {{ <caret>something }}
        """, "pebble.tests.Result")
    }

    fun test_unknown_set_type_stays_unknown() {
        assertTemplateType("""
            {% set something = missing.method() %}
            {{ <caret>something }}
        """, null)
    }

    fun test_self_referencing_set_does_not_recurse() {
        assertTemplateType("""
            {% set something = something %}
            {{ <caret>something }}
        """, null)
    }

    fun test_self_referencing_for_does_not_recurse() {
        assertTemplateType("""
            {% for something in something %}
                {{ <caret>something }}
            {% endfor %}
        """, "java.lang.Object")
    }

    private fun assertTemplateType(template: String, expectedType: String?) {
        myFixture.addClass("package java.lang; public interface Iterable<T> {}")
        myFixture.addClass("""
            package pebble.tests;
            public class Model {
                public Result method() { return null; }
                public Result method(Model argument) { return null; }
                public Results<Result> results() { return null; }
            }
        """.trimIndent())
        myFixture.addClass("""
            package pebble.tests;
            public class Result {
                public Model next() { return null; }
            }
        """.trimIndent())
        myFixture.addClass("""
            package pebble.tests;
            public interface Results<T> extends BaseResults<T> {}
        """.trimIndent())
        myFixture.addClass("""
            package pebble.tests;
            public interface BaseResults<T> extends java.lang.Iterable<T> {
                T first();
                Results<T> slice(int from, int to);
            }
        """.trimIndent())
        myFixture.configureByText(PebbleFileType.INSTANCE, """
            {# @pebvariable name="model" type="pebble.tests.Model" #}
            {# @pebvariable name="list" type="pebble.tests.Results<pebble.tests.Result>" #}
        """.trimIndent() + "\n" + template.trimIndent())
        val visitor = ExpressionTypeVisitor()
        visitor.visitElement(findExpression(myFixture.caretOffset)!!)
        assertEquals(expectedType, visitor.type?.canonicalText)
    }

    private fun findExpression(offset: Int) = findLastParent(
            myFixture.file.findElementAt(offset),
            Condition { it.node?.elementType == PebbleParserDefinition.rules[PebbleParser.RULE_expression] }
    )

    private fun findLastParent(element: PsiElement?, condition: Condition<in PsiElement>): PsiElement? {
        var parent = element
        var lastMatchingParent: PsiElement? = null

        while (parent != null) {
            if (condition.value(parent)) {
                lastMatchingParent = parent
            }
            parent = parent.parent
        }
        return lastMatchingParent
    }

}
