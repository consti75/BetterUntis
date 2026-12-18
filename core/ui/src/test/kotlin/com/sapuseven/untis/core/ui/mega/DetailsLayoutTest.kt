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
	fun roundTripKeepsOrderAndHidden() {
		val layout = DetailsLayout().move(DetailsBlock.HOMEWORK, -5).toggle(DetailsBlock.LATENESS)
		val parsed = DetailsLayout.parse(layout.serialize())
		assertEquals(layout, parsed)
		assertEquals(DetailsBlock.HOMEWORK, parsed.order.first())
		assertTrue(DetailsBlock.LATENESS !in parsed.visible)
	}

	@Test
	fun missingBlocksAreAppendedAndUnknownIgnored() {
		val parsed = DetailsLayout.parse("TOPIC,-PEOPLE,FOO,TOPIC")
		assertEquals(DetailsBlock.TOPIC, parsed.order[0])
		assertEquals(DetailsBlock.PEOPLE, parsed.order[1])
		assertEquals(DetailsBlock.entries.size, parsed.order.size)
		assertEquals(setOf(DetailsBlock.PEOPLE), parsed.hidden)
	}
}
