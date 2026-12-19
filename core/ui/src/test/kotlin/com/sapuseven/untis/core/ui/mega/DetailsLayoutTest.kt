package com.sapuseven.untis.core.ui.mega

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailsLayoutTest {
	@Test
	fun emptyIsDefault() {
		assertTrue(DetailsLayout.parse("").isDefault())
		assertEquals("", DetailsLayout().serialize())
	}

	@Test
	fun roundTripKeepsOrderHiddenSizeAndWidth() {
		val layout = DetailsLayout()
			.move(DetailsBlock.HOMEWORK, -20)
			.toggle(DetailsBlock.LATENESS)
			.withSize(DetailsBlock.TOPIC, 90)
			.withWidth(DetailsBlock.INFO, 3)
		val parsed = DetailsLayout.parse(layout.serialize())
		assertEquals(layout, parsed)
		assertEquals(DetailsBlock.HOMEWORK, parsed.order.first())
		assertEquals(3, parsed.widthOf(DetailsBlock.INFO))
	}

	@Test
	fun oldPeopleBlockBecomesThreeBlocks() {
		val parsed = DetailsLayout.parse("TOPIC,-PEOPLE@90,FOO")
		assertEquals(listOf(DetailsBlock.TOPIC, DetailsBlock.TEACHER, DetailsBlock.CLASS, DetailsBlock.ROOM), parsed.order.take(4))
		assertEquals(setOf(DetailsBlock.TEACHER, DetailsBlock.CLASS, DetailsBlock.ROOM), parsed.hidden)
		assertEquals(90, parsed.sizeOf(DetailsBlock.ROOM))
		assertEquals(DetailsBlock.entries.size, parsed.order.size)
	}

	@Test
	fun rowsPackNarrowBlocksSideBySide() {
		val layout = DetailsLayout().withWidth(DetailsBlock.INFO, 2).withWidth(DetailsBlock.TEAMS, 4)
		val rows = layout.rows(layout.visible)
		assertEquals(listOf(DetailsBlock.TEACHER), rows[0])
		assertEquals(listOf(DetailsBlock.CLASS, DetailsBlock.ROOM), rows[1])
		assertEquals(listOf(DetailsBlock.INFO, DetailsBlock.TEAMS), rows[2])
	}

	@Test
	fun widthsSnapToAllowedValues() {
		assertEquals(6, DetailsLayout().withWidth(DetailsBlock.TOPIC, 5).widthOf(DetailsBlock.TOPIC))
		assertEquals(2, DetailsLayout().withWidth(DetailsBlock.TOPIC, 1).widthOf(DetailsBlock.TOPIC))
	}

	@Test
	fun subjectLayoutsOverrideOnlyTheirSubject() {
		val bio = DetailsLayout().toggle(DetailsBlock.INFO).withWidth(DetailsBlock.TEACHER, 3)
		val layouts = DetailsLayouts().with(null, DetailsLayout().move(DetailsBlock.TOPIC, -3)).with("BIO", bio)
		val parsed = DetailsLayouts.parse(layouts.standard.serialize(), layouts.serializeSubjects())
		assertEquals(layouts, parsed)
		assertEquals(bio, parsed.forSubject("BIO"))
		assertEquals(parsed.standard, parsed.forSubject("M"))
		assertEquals(parsed.standard, parsed.forSubject(null))
		// eigene Anordnung, die genau dem Werkszustand entspricht, bleibt trotzdem eigene
		val plain = DetailsLayouts().with("D", DetailsLayout().move(DetailsBlock.TOPIC, -3)).with("E", DetailsLayout())
		val again = DetailsLayouts.parse("", plain.serializeSubjects())
		assertEquals(true, again.hasOwn("E"))
		assertEquals(false, again.without("E").hasOwn("E"))
	}
}
