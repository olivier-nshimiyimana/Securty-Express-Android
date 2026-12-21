package com.securityexpress.patrol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PatrolLogicTest {
    @Test
    fun frenchMobileFormatsMatch() {
        assertEquals(
            PhoneNumbers.normalize("+33 6 12 34 56 78"),
            PhoneNumbers.normalize("06 12 34 56 78")
        )
        assertEquals(
            PhoneNumbers.normalize("0033 6.12.34.56.78"),
            PhoneNumbers.normalize("0612345678")
        )
    }

    @Test
    fun drcMobileFormatsMatch() {
        assertEquals(
            PhoneNumbers.normalize("+243 81 234 56 78"),
            PhoneNumbers.normalize("0812345678")
        )
        assertEquals(
            PhoneNumbers.normalize("00243 81 234 56 78"),
            PhoneNumbers.normalize("081 234 56 78")
        )
        assertEquals(true, PhoneNumbers.matches("+243810000042", "0810000042"))
        assertEquals(true, PhoneNumbers.matches("tel:+243810000042", "810000042"))
    }

    @Test
    fun blankNumbersAreIgnored() {
        assertNull(PhoneNumbers.normalize(null))
        assertNull(PhoneNumbers.normalize("   "))
        assertNull(PhoneNumbers.normalize("centrale"))
    }

    @Test
    fun secondEventInsideFourSecondsIsTheSameCall() {
        val first = 1_000L
        assertEquals(RingDecision.Duplicate, RingClassifier.classify(first, first + 3_999L))
    }

    @Test
    fun secondCallInsideThirtyFiveSecondsIsTamper() {
        val first = 1_000L
        assertEquals(RingDecision.Tamper, RingClassifier.classify(first, first + 4_000L))
        assertEquals(RingDecision.Tamper, RingClassifier.classify(first, first + 34_999L))
    }

    @Test
    fun callAfterTheTamperWindowIsANewPanic() {
        val first = 1_000L
        assertEquals(RingDecision.Panic, RingClassifier.classify(null, first))
        assertEquals(RingDecision.Panic, RingClassifier.classify(first, first + 35_000L))
    }

    @Test
    fun smsKeywordsChooseTheAlert() {
        assertEquals(AlertTypes.TAMPER_SMS, AlertTypes.forSms("TAMPER ouvert"))
        assertEquals(AlertTypes.TAMPER_SMS, AlertTypes.forSms("effraction garage"))
        assertEquals(AlertTypes.PANIC_SMS, AlertTypes.forSms("alarme salon"))
    }

    @Test
    fun alertHashSmsExtractsDeviceId() {
        assertEquals("LUB-HOME-0042", AlertSmsParser.extractDeviceId("ALERT#LUB-HOME-0042"))
        assertEquals("TEST-BOX-01", AlertSmsParser.extractDeviceId("alert: TEST-BOX-01 TAMPER"))
        assertNull(AlertSmsParser.extractDeviceId("alarme salon"))
    }
}
