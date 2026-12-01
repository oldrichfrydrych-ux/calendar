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

    /**
     * A keyword has to start where a word starts.
     *
     * "let" inside "balet" was sending Olda's daughter's ballet to the aeroplane, and the table
     * could not be fixed by writing the keyword more carefully: it is a substring match, and
     * every Czech word that happens to contain another one is the same bug waiting.
     */
    @Test fun aKeywordInsideAnotherWordIsNotAMatch() {
        assertNull(iconFor("Balet"))
        assertNull(iconFor("Terka balet"))
        assertNull(iconFor("Rozhovor s Pavlem"))
    }

    /** And the word itself still earns its icon. */
    @Test fun theWordItselfStillCounts() {
        assertEquals(EventIcon.TRAVEL, iconFor("Let do Prahy"))
        assertEquals(EventIcon.TRAVEL, iconFor("Ranní let"))
        assertEquals(EventIcon.CALL, iconFor("Hovor s účetní"))
    }

    /**
     * An audit of his is work he does, not a room full of people.
     *
     * It was under the meeting glyph, which made "Týdenní audit" — a morning on his own with a
     * checklist — look like a meeting he had to attend.
     */
    @Test fun anAuditIsWorkRatherThanAMeeting() {
        assertEquals(EventIcon.WORK, iconFor("Týdenní audit"))
        assertEquals(EventIcon.WORK, iconFor("Audit skladu"))
    }

    /** Deterministic, so the same event never changes its icon between screens. */
    @Test fun theFirstMatchWins() {
        assertEquals(EventIcon.SPORT, iconFor("Trénink a koncert"))
        assertEquals(EventIcon.SPORT, iconFor("Trénink"))
        assertEquals(EventIcon.MUSIC, iconFor("Koncert"))
    }
}
