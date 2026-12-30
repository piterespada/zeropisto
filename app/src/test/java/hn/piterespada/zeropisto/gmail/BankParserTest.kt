package hn.piterespada.zeropisto.gmail

import org.junit.Assert.*
import org.junit.Test

class BankParserTest{
    @Test fun bacAuthorization(){
        val n=BankParser.parse("one@example.com","123","BAC <notificacion_hn@baccredomatic.com>","BAC Credomatic Informa","Compra autorizada\nComercio: Supermercado ficticio\nMonto: HNL 1,250.50\nTarjeta: ****1234",100L)!!
        assertEquals(-125050L,n.amountMinor!!);assertEquals("HNL",n.currency);assertEquals("1234",n.suffix);assertEquals("review",n.state)
    }
    @Test fun occidenteDollar(){
        val n=BankParser.parse("one@example.com","a","notificaciones@bancocci.hn","TRANSACCION AUTORIZADA","Monto: USD 12.25\nComercio: Ejemplo",100)!!
        assertEquals(-1225L,n.amountMinor!!);assertEquals("USD",n.currency)
    }
    @Test fun declinedAndAmbiguous(){
        assertEquals("ignored",BankParser.parse("a","b","notificaciones@bancocci.hn","Transacción rechazada","Compra L. 50.00",0)!!.state)
        assertNull(BankParser.parse("a","b","notificaciones@bancocci.hn","Compra","Monto L. 50.00 y USD 2.00",0)!!.amountMinor)
        assertNull(BankParser.parse("a","b","fake@example.com","Compra","Monto HNL 10.00",0))
    }
    @Test fun tableLayouts(){
        val bac=BankParser.parse("u","x","notificacion_hn@baccredomatic.com","BAC Credomatic Informa","Comercio\nMonto\nTienda ficticia\nUSD 5.75\nHorario\n2026/12/01-12:01:00\nTipo de compra\nEstado\nInternet\nAprobada",100L)!!
        assertEquals("Tienda ficticia",bac.merchant);assertEquals(-575L,bac.amountMinor!!)
        val cash=BankParser.parse("u","y","alerta@baccredomatic.com","Notificación Movimiento Monetario","Monto enviado\n15.20 LPS.",100L)!!
        assertEquals(-1520L,cash.amountMinor!!)
    }
    @Test fun idIsMailboxScoped(){
        assertEquals(BankParser.id("A@example.com","1"),BankParser.id("a@example.com","1"))
        assertNotEquals(BankParser.id("a@example.com","1"),BankParser.id("b@example.com","1"))
        assertNotEquals(BankParser.id("a@example.com","1"),BankParser.id("a@example.com","2"))
    }
    @Test fun centsExact(){assertEquals(123456L,BankParser.cents("1.234,56")!!);assertEquals(123456L,BankParser.cents("1,234.56")!!)}
}
