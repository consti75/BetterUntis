package com.sapuseven.untis.feature.timetable.details

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.sapuseven.untis.core.model.timetable.Element
import com.sapuseven.untis.core.ui.mega.megaCardBorder
import com.sapuseven.untis.core.ui.mega.megaCardColors
import com.sapuseven.untis.feature.timetable.R

/**
 * MEGA Untis: Lehrkraft, Klasse und Raum einer Stunde als Kacheln im Stil der Karten darunter.
 * Die Lehrkraft bekommt die ganze Breite (lange Namen), Klasse und Raum stehen nebeneinander.
 * Antippen öffnet wie bisher den Stundenplan der Lehrkraft, Klasse oder des Raums.
 */
@Composable
internal fun LessonPeopleTiles(
	teachers: List<Element>,
	classes: List<Element>,
	rooms: List<Element>,
	onElementClick: (Element) -> Unit,
	modifier: Modifier = Modifier,
) {
	if (teachers.isEmpty() && classes.isEmpty() && rooms.isEmpty()) return
	Column(
		verticalArrangement = Arrangement.spacedBy(12.dp),
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 8.dp)
	) {
		if (teachers.isNotEmpty()) PeopleTile(
			icon = com.sapuseven.untis.core.ui.R.drawable.core_ui_teachers,
			label = stringResource(if (teachers.size > 1) R.string.feature_timetable_mega_detail_teachers else R.string.feature_timetable_mega_detail_teacher),
			elements = teachers,
			longNames = true,
			onElementClick = onElementClick,
			modifier = Modifier.fillMaxWidth()
		)
		if (classes.isNotEmpty() || rooms.isNotEmpty()) Row(
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			modifier = Modifier
				.fillMaxWidth()
				.height(IntrinsicSize.Min)
		) {
			if (classes.isNotEmpty()) PeopleTile(
				icon = com.sapuseven.untis.core.ui.R.drawable.core_ui_classes,
				label = stringResource(if (classes.size > 1) R.string.feature_timetable_mega_detail_classes else R.string.feature_timetable_mega_detail_class),
				elements = classes,
				onElementClick = onElementClick,
				fillHeight = true,
				modifier = Modifier
					.weight(1f)
					.fillMaxHeight()
			)
			if (rooms.isNotEmpty()) PeopleTile(
				icon = com.sapuseven.untis.core.ui.R.drawable.core_ui_rooms,
				label = stringResource(if (rooms.size > 1) R.string.feature_timetable_mega_detail_rooms else R.string.feature_timetable_mega_detail_room),
				elements = rooms,
				onElementClick = onElementClick,
				fillHeight = true,
				modifier = Modifier
					.weight(1f)
					.fillMaxHeight()
			)
		}
	}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeopleTile(
	@DrawableRes icon: Int,
	label: String,
	elements: List<Element>,
	onElementClick: (Element) -> Unit,
	modifier: Modifier = Modifier,
	longNames: Boolean = false,
	/** Kachel in der Reihe: so hoch wie die Nachbarkachel */
	fillHeight: Boolean = false,
) {
	val single = elements.singleOrNull()
	Card(
		shape = RoundedCornerShape(20.dp),
		colors = megaCardColors(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)),
		border = megaCardBorder(),
		modifier = modifier
	) {
		Column(
			Modifier
				.fillMaxWidth()
				.then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
				// Nur ein Eintrag: die ganze Kachel ist antippbar
				.then(if (single != null) Modifier.clickable { onElementClick(single) } else Modifier)
				.padding(14.dp)
		) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Box(
					contentAlignment = Alignment.Center,
					modifier = Modifier
						.size(32.dp)
						.background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
				) {
					Icon(painterResource(icon), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
				}
				Spacer(Modifier.width(10.dp))
				Text(
					label,
					style = MaterialTheme.typography.labelLarge,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
			FlowRow(
				horizontalArrangement = Arrangement.spacedBy(6.dp),
				verticalArrangement = Arrangement.spacedBy(4.dp),
				modifier = Modifier.padding(top = 10.dp)
			) {
				elements.forEach { element ->
					val name = (if (longNames) element.longName else element.shortName).ifBlank { element.shortName }
					Text(
						name,
						style = MaterialTheme.typography.titleMedium.let {
							if (element.replaced) it.copy(textDecoration = TextDecoration.LineThrough) else it
						},
						fontWeight = FontWeight.SemiBold,
						color = if (element.replaced) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
						modifier = if (single != null) Modifier else Modifier
							.clip(RoundedCornerShape(50))
							.clickable { onElementClick(element) }
							.padding(horizontal = 4.dp, vertical = 2.dp)
					)
				}
			}
		}
	}
}
