package cz.olda.doday.ui.icon

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Reading an event's own words to decide what it is.
 *
 * Every title here is one that is actually on Olda's calendar, so the table is matched against
 * the thing it has to work on rather than against invented examples.
 */
class EventIconTest {

    @Test fun gymIsSport() = assertEquals(EventIcon.SPORT, iconFor("Gym"))

    @Test fun narozeninyIsBirthday() =
        assertEquals(EventIcon.BIRTHDAY, iconFor("Viktor Lukšík – narozeniny"))

    @Test fun koncertIsMusic() = assertEquals(EventIcon.MUSIC, iconFor("Háňa koncert"))

    @Test fun matematikaIsStudy() =
        assertEquals(EventIcon.STUDY, iconFor("B_Ma_1/vEKFPH: Matematika 1"))

    @Test fun ucetnictviIsMoney() =
        assertEquals(EventIcon.MONEY, iconFor("Účetnictví: Oceňování"))

    @Test fun poradaIsMeeting() = assertEquals(EventIcon.MEETING, iconFor("Porada útvaru"))

    @Test fun zavolatIsCall() = assertEquals(EventIcon.CALL, iconFor("Zavolat domů"))

    @Test fun fotkyIsPhoto() = assertEquals(EventIcon.PHOTO, iconFor("Vytřídit fotky z léta"))

    @Test fun diacriticsDoNotMatter() {
        assertEquals(EventIcon.MONEY, iconFor("UCETNICTVI"))
        assertEquals(EventIcon.MONEY, iconFor("účetnictví"))
        assertEquals(EventIcon.MONEY, iconFor("Účetnictví: Oceňování"))
    }

    /** Every one of his routine study events carries this prefix. */
    @Test fun theRoutinePrefixIsIgnored() {
        assertEquals(EventIcon.STUDY, iconFor("Ráno · Matematika: Posloupnosti, limita posloupnosti"))
    }

    @Test fun nothingRecognisedIsNull() {
        assertNull(iconFor("(bez názvu)"))
        assertNull(iconFor("NW Plan"))
        assertNull(iconFor(""))
    }

    /** Deterministic, so the same event never changes its icon between screens. */
    @Test fun theFirstMatchWins() {
        assertEquals(EventIcon.SPORT, iconFor("Trénink a koncert"))
        assertEquals(EventIcon.SPORT, iconFor("Trénink"))
        assertEquals(EventIcon.MUSIC, iconFor("Koncert"))
    }
}
