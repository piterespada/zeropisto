package hn.piterespada.zeropisto.model

import hn.piterespada.zeropisto.data.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class LedgerTest {
    private val a=Account("a","BAC","HNL",10000,openingEpoch=100)
    private fun movement(amount:Long,epoch:Long=110,kind:String="normal",state:String="posted",deleted:Long?=null)=
        Movement("m","a","Test",amount,"HNL",epoch,null,state=state,kind=kind,deletedAt=deleted)
    @Test fun parsesWithoutFloatingPoint(){
        assertEquals(1025L,Ledger.parse("10,25"))
        assertEquals(-99L,Ledger.parse("-0.99",true))
        assertTrue(runCatching{Ledger.parse("10.001")}.isFailure)
        assertTrue(runCatching{Ledger.parse("0")}.isFailure)
    }
    @Test fun openingBalanceAndPosting(){
        assertEquals(9500L,Ledger.balance(a,listOf(movement(-500),movement(-200,99),movement(-100,state="pending"),movement(-100,deleted=120))))
        assertEquals(10000L,Ledger.balance(a,listOf(movement(-500)),110))
    }
    @Test fun splitMustBeExact(){
        assertTrue(Ledger.validAllocations(100,mapOf("a" to 30L,"b" to 70L)))
        assertFalse(Ledger.validAllocations(100,mapOf("a" to 30L,"b" to 69L)))
        assertFalse(Ledger.validAllocations(100,mapOf("a" to -1L,"b" to 101L)))
    }
    @Test fun transfersAndAdjustmentsNotConsumption(){
        assertTrue(Ledger.spending(movement(-1)))
        assertTrue(Ledger.income(movement(1)))
        assertFalse(Ledger.spending(movement(-1,kind="transfer")))
        assertFalse(Ledger.income(movement(1,kind="adjustment")))
    }
    @Test fun honduranPeriodsAndConversion(){
        val day=LocalDate.of(2026,12,29)
        assertEquals(LocalDate.of(2026,12,16) to day,Ledger.range("Quincena",day))
        assertEquals(LocalDate.of(2026,11,29) to day,Ledger.range("31 días",day))
        assertEquals(day,Ledger.date(Ledger.dayMillis(day)))
        assertEquals(2501L,Ledger.conversion(100,BigDecimal("25.005")))
    }
}
