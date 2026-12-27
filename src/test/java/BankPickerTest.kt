package ir.sarvaght

import org.junit.Test
import org.junit.Assert.*

class BankPickerTest {
    @Test fun searchBeyondFirstSixty() {
        val senders=(1..101).map { Sender("BANK$it",bank=true) }
        assertEquals(101,senders.matching(emptyList(),false,"").size)
        assertEquals("BANK101",senders.matching(emptyList(),false,"bank۱۰۱").single().address)
    }
    @Test fun chosenSendersExcludedFromBothLists() {
        val chosen=bankNames(" A، B, A , ")
        assertEquals(listOf("A","B"),chosen)
        val senders=listOf(Sender("A",bank=true),Sender("B"),Sender("C"))
        assertTrue(senders.matching(chosen,false,"").isEmpty())
        assertEquals("C",senders.matching(chosen,true,"").single().address)
    }
    @Test fun oldMessagesIdentifyBankButDoNotCount() {
        val s=Sender("Test")
        s.count("برداشت ۹۰۰ ریال",false)
        assertTrue(s.bank)
        assertEquals(0,s.messages)
        assertEquals(0,s.withdrawals)
    }
    @Test fun noOtpOrDepositCountedAsDebit() {
        val s=Sender("Test")
        s.count("واریز ۳۰۰ ریال",true)
        s.count("رمز پویا 123456 برای برداشت ۴۰۰ ریال",true)
        s.count("برداشت ۵۰۰ ریال",true)
        assertEquals(3,s.messages)
        assertEquals(1,s.withdrawals)
        assertFalse(s.toString().contains("123456"))
    }
}
