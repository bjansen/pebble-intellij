package com.github.bjansen.intellij.pebble.codeInspection

import com.github.bjansen.intellij.pebble.lang.PebbleFileType
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase
import java.io.File

class UnknownAttributeInspectionTest : LightJavaCodeInsightFixtureTestCase() {

    override fun getTestDataPath(): String {
        return "src/test/resources/inspections"
    }

    fun testInspectionOfSetMethodResult() {
        myFixture.addClass("package pebble.tests; public class Result { public void knownMethod() {} }")
        myFixture.addClass("package pebble.tests; public class Model { public Result method() { return null; } }")
        myFixture.configureByText(PebbleFileType.INSTANCE, """
            {# @pebvariable name="model" type="pebble.tests.Model" #}
            {% set something = model.method() %}
            {{ something.knownMethod() }}
            {{ something.unknownMethod() }}
        """.trimIndent())
        myFixture.enableInspections(UnknownAttributeInspection::class.java)
        val highlights = myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }
        assertEquals(1, highlights.size)
        assertEquals("Attribute [unknownMethod] of [pebble.tests.Result] does not exist or can not be accessed",
            highlights.single().description)
    }

    fun testInspection() {
        myFixture.configureByFile("unknownRefs.peb")
        myFixture.enableInspections(UnknownAttributeInspection::class.java)
        myFixture.addClass(File("src/test/resources/completion/identifiers/MyClass.java").readText(Charsets.UTF_8))
        myFixture.addClass(File("src/test/resources/completion/identifiers/MyClass2.java").readText(Charsets.UTF_8))

        val highlights = myFixture.doHighlighting()

        assertEquals(5, highlights.size)

        // attributes of variable
        val first = highlights[0]
        assertEquals(74, first.actualStartOffset)
        assertEquals(81, first.actualEndOffset)
        assertEquals("Attribute [unknown] of [pebble.tests.MyClass2] does not exist or can not be accessed", first.description)

        val second = highlights[1]
        assertEquals(92, second.actualStartOffset)
        assertEquals(105, second.actualEndOffset)
        assertEquals("Attribute [unknownMethod] of [pebble.tests.MyClass2] does not exist or can not be accessed", second.description)

        // attribute of field
        val third = highlights[2]
        assertEquals(125, third.actualStartOffset)
        assertEquals(132, third.actualEndOffset)
        assertEquals("Attribute [unknown] of [pebble.tests.MyClass] does not exist or can not be accessed", third.description)

        // attribute of method
        val fourth = highlights[3]
        assertEquals(159, fourth.actualStartOffset)
        assertEquals(166, fourth.actualEndOffset)
        assertEquals("Attribute [unknown] of [pebble.tests.MyClass] does not exist or can not be accessed", fourth.description)

        // dereferencing a void type
        val fifth = highlights[4]
        assertEquals(190, fifth.actualStartOffset)
        assertEquals(197, fifth.actualEndOffset)
        assertEquals("Attempt to get attribute of null object", fifth.description)
    }

    fun testInspectionOnMap() {
        myFixture.configureByFile("mapRefs.peb")
        myFixture.enableInspections(UnknownAttributeInspection::class.java)
        myFixture.addClass(File("src/test/resources/inspections/Map.java").readText(Charsets.UTF_8))

        val highlights = myFixture.doHighlighting()

        assertEquals(0, highlights.size)
    }

    fun testInspectionOnLiterals() {
        myFixture.configureByFile("literals.peb")
        myFixture.enableInspections(UnknownAttributeInspection::class.java)
        myFixture.addClass(File("src/test/resources/completion/identifiers/String.java").readText(Charsets.UTF_8))
        myFixture.addClass(File("src/test/resources/completion/identifiers/Long.java").readText(Charsets.UTF_8))
        myFixture.addClass(File("src/test/resources/completion/identifiers/Double.java").readText(Charsets.UTF_8))

        val highlights = myFixture.doHighlighting()

        assertEquals(1, highlights.size)
        assertEquals("Attribute [noExistas] of [java.lang.Long] does not exist or can not be accessed", highlights[0].description)
    }
}
