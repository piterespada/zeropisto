package hn.piterespada.zeropisto.model

import hn.piterespada.zeropisto.data.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import java.util.Locale

object Ledger {
    val zone:ZoneId=ZoneId.of("America/Tegucigalpa")
    const val MAX_MINOR=999_999_999_99L
    fun parse(text:String, signed:Boolean=false):Long {
        val clean=text.trim().replace(',','.')
        require(clean.matches(Regex(if(signed) "-?\\d+(\\.\\d{1,2})?" else "\\d+(\\.\\d{1,2})?"))) { "Ingresa una cantidad con hasta dos decimales." }
        val n=BigDecimal(clean).movePointRight(2).longValueExact()
        require(n in -MAX_MINOR..MAX_MINOR && (signed || n>0)) { "Cantidad fuera de rango." }
        return n
    }
    fun format(n:Long,currency:String="HNL")=(if(currency=="USD") "$ " else "L ")+String.format(Locale.US,"%,.2f",BigDecimal.valueOf(n,2))
    fun input(n:Long)=BigDecimal.valueOf(n,2).toPlainString()
    fun dayMillis(date:LocalDate)=date.atStartOfDay(zone).toInstant().toEpochMilli()
    fun date(epoch:Long)=Instant.ofEpochMilli(epoch).atZone(zone).toLocalDate()
    fun today()=LocalDate.now(zone)
    fun endExclusive(date:LocalDate)=dayMillis(date.plusDays(1))
    fun posted(m:Movement)=m.state=="posted" && m.deletedAt==null
    fun balance(a:Account,movements:List<Movement>,until:Long=Long.MAX_VALUE):Long =
        movements.filter{posted(it)&&it.accountId==a.id&&it.epochMillis>=a.openingEpoch&&it.epochMillis<until}
            .fold(a.openingMinor){s,m->Math.addExact(s,m.amountMinor)}
    fun validAllocations(total:Long,parts:Map<String,Long>):Boolean =
        total>0 && parts.isNotEmpty() && parts.values.all{it>0} &&
            runCatching{parts.values.fold(0L,Math::addExact)==total}.getOrDefault(false)
    fun spending(m:Movement)=posted(m)&&m.kind=="normal"&&m.amountMinor<0
    fun income(m:Movement)=posted(m)&&m.kind=="normal"&&m.amountMinor>0
    fun normalized(text:String)=text.trim().lowercase(Locale.ROOT).replace(Regex("\\s+")," ")
    fun range(period:String,today:LocalDate= today()):Pair<LocalDate,LocalDate> = when(period){
        "31 días" -> today.minusDays(30) to today
        "Semana" -> today.minusDays((today.dayOfWeek.value-1).toLong()) to today
        "Quincena" -> today.withDayOfMonth(if(today.dayOfMonth<=15)1 else 16) to today
        else -> today.withDayOfMonth(1) to today
    }
    fun conversion(minor:Long,rate:BigDecimal):Long{
        require(rate.signum()>0)
        return BigDecimal.valueOf(minor).multiply(rate).setScale(0,RoundingMode.HALF_UP).longValueExact()
    }
}
