package ir.sarvaght
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate

class Checks {
 @Test fun calendar(){
    assertEquals("1404/01/01",solar(LocalDate.of(2025,3,21)).toString())
    for(i in 0..30000){
        val d=LocalDate.of(1980,1,1).plusDays(i.toLong())
        assertEquals(d,solar(d).date())
    }
 }
 @Test fun repeatDates(){
    assertEquals("1404/12/29",Solar(1403,12,30).shift(12).toString())
    assertEquals("1403/07/30",Solar(1403,6,31).shift(1).toString())
    assertEquals("1404/01/31",Solar(1403,7,30).shift(6,31).toString())
 }
 @Test fun payments(){
    assertTrue(canPay(2,3,false))
    assertFalse(canPay(2,3,true))
    assertFalse(canPay(3,3,false))
 }
 @Test fun banks(){
    assertEquals(123000L,withdrawal("XX.XXX.X\n-123,000  \n10/06_00:23\nمانده: 500"))
    assertEquals(45000L,withdrawal("حسابXXX\nبرداشت45,000\nمانده999\n05/10/05-20:38"))
    assertEquals(175000L,withdrawal("بانك رفاه\nحساب XXX\nبرداشت175,000-\nبابت تسهيلات XXX\nمانده500"))
    assertEquals(18000L,withdrawal("برداشت: ۱٬۸۰۰ تومان"))
    assertNull(withdrawal("رمز برداشت 123456"))
    assertNull(withdrawal("واریز: 333 ریال"))
 }
}
