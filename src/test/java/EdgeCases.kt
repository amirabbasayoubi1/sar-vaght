package ir.sarvaght

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class EdgeCases {
    private val start = stamp("۱۴۰۳/۱۲/۳۰", "۲۳:۵۹")

    @Test fun nowruz() = assertEquals(LocalDate.of(2024, 3, 20), Solar(1403, 1, 1).date())
    @Test fun rejectNonLeapDay() {
        assertThrows(IllegalArgumentException::class.java) { Solar(1404, 12, 30) }
    }
    @Test fun rejectInvalidMonth() {
        assertThrows(IllegalStateException::class.java) { Solar(1404, 13, 1) }
    }
    @Test fun oneTimeStops() = assertEquals(0L, advance(start, 0, 1, 30))
    @Test fun dailyCrossesNewYear() {
        val next = advance(start, 1, 1, 30)
        assertEquals("1404/01/01", day(next).toString())
        assertEquals("23:59", clock(next))
    }
    @Test fun fortnight() = assertEquals("1404/01/14", day(advance(start, 2, 2, 30)).toString())
    @Test fun annualLeapClamp() = assertEquals("1404/12/29", day(advance(start, 4, 1, 30)).toString())
    @Test fun monthlyRestoresOriginalDay() {
        val t = stamp("1403/06/31", "08:10")
        val short = advance(t, 3, 6, 31)
        assertEquals("1403/12/30", day(short).toString())
        assertEquals("1404/01/31", day(advance(short, 3, 1, 31)).toString())
    }
    @Test fun mixedNumerals() = assertEquals("123456", "١۲3۴۵٦".latin())
    @Test fun arabicToman() = assertEquals(12340L, withdrawal("برداشت ١٬٢٣٤ تومان"))
    @Test fun signedDebitIgnoresBalance() = assertEquals(4567L, withdrawal("XXX\n−۴٬۵۶۷\nمانده ۹۹۹۹"))
    @Test fun ignoreDeposit() = assertNull(withdrawal("واریز ۲۰۰۰ ریال\nمانده ۴۰۰۰"))
    @Test fun ignoreVerification() {
        for (prefix in listOf("رمز پویا", "کد تأیید", "OTP", "تایید"))
            assertNull(withdrawal("$prefix 111111\nبرداشت 20000 ریال"))
    }
    @Test fun ignoreBalance() = assertNull(withdrawal("مانده: ۹۹۹ ریال"))
    @Test fun rejectZero() = assertNull(withdrawal("برداشت ۰ تومان"))
    @Test fun preventOverflow() = assertNull(withdrawal("برداشت 922337203685477581 تومان"))
    @Test fun lastInstallment() {
        assertTrue(canPay(23, 24, false))
        assertFalse(canPay(24, 24, false))
    }
    @Test fun duplicatePayment() = assertFalse(canPay(0, 12, true))
    @Test fun invalidCounts() {
        assertFalse(canPay(-1, 12, false))
        assertFalse(canPay(0, 0, false))
    }
}
