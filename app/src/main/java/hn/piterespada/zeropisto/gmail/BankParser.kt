package hn.piterespada.zeropisto.gmail

import hn.piterespada.zeropisto.data.BankNotice
import java.math.BigDecimal
import java.text.Normalizer
import java.util.Locale
import java.security.MessageDigest

object BankParser {
    val senders=mapOf("notificacion_hn@baccredomatic.com" to "BAC","alerta@baccredomatic.com" to "BAC","notificaciones@bancocci.hn" to "Occidente")
    val query="{"+senders.keys.joinToString(" "){"from:"+it}+"}"
    fun norm(s:String)=Normalizer.normalize(s,Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"").lowercase(Locale.ROOT)
    fun sender(from:String):String=from.substringAfterLast('<',from).substringBefore('>').trim().lowercase(Locale.ROOT)
    fun id(email:String,gmailId:String)=MessageDigest.getInstance("SHA-256").digest((email.lowercase(Locale.ROOT)+":"+gmailId).toByteArray()).joinToString(""){"%02x".format(it)}
    private val amount=Regex("(?i)(?<![a-z])(HNL|USD|US\\$|LPS?\\.?|\\$|L\\.?)\\s*([0-9][0-9.,]*[0-9]|[0-9])")
    fun cents(raw:String):Long?=runCatching{
        val s=raw.trim().trimEnd('.')
        val last=s.lastIndexOfAny(charArrayOf('.',','))
        val tail=if(last<0)0 else s.length-last-1
        val canonical=if(last>=0&&tail in 1..2) s.substring(0,last).replace(",","").replace(".","")+"."+s.substring(last+1) else s.replace(",","").replace(".","")
        BigDecimal(canonical).movePointRight(2).longValueExact().takeIf{it in 1..99_999_999_999L}
    }.getOrNull()
    fun parse(email:String,gmailId:String,from:String,subject:String,body:String,epoch:Long):BankNotice?{
        val bank=senders[sender(from)]?:return null
        val all=norm(subject+"\n"+body)
        val declined=Regex("rechazad|denegad|declinad|reversad|anulad|cancelad|no autorizad").containsMatchIn(all)
        val incoming=Regex("deposito recibido|transferencia recibida|abono recibido|credito a su cuenta|monto recibido").containsMatchIn(all)
        val outgoing=Regex("compra|consumo|transaccion autorizada|monto enviado|transferencia enviada|debito|retiro").containsMatchIn(all)
        val values=amount.findAll(body).mapNotNull { m ->
            val n=cents(m.groupValues[2])?:return@mapNotNull null
            val currency=if(m.groupValues[1].uppercase(Locale.ROOT).contains("$")||m.groupValues[1].equals("USD",true))"USD" else "HNL"
            currency to n
        }.distinct().toList()
        val suffixValues=Regex("(?i)([0-9][0-9.,]*[0-9]|[0-9])\\s*(HNL|USD|LPS?\\.|L\\.)").findAll(body).mapNotNull{m->
            val n=cents(m.groupValues[1])?:return@mapNotNull null
            (if(m.groupValues[2].equals("USD",true))"USD" else "HNL") to n
        }.toList()
        val value=(values+suffixValues).distinct().singleOrNull()
        val rows=body.lines().map{it.trim()}.filter{it.isNotEmpty()}
        val tableMerchant=rows.indexOfFirst{norm(it)=="comercio"}.takeIf{it>=0}?.let{i->
            val next=rows.getOrNull(i+1)
            if(next!=null&&norm(next)=="monto")rows.getOrNull(i+2) else next
        }
        val merchant=Regex("(?im)(?:comercio|establecimiento|merchant|beneficiario)\\s*[:=]\\s*([^\\r\\n]{1,100})").find(body)?.groupValues?.get(1)?.trim()
            ?:tableMerchant?.takeIf{it.isNotBlank()&&norm(it)!="monto"}
            ?:if(incoming)"Ingreso bancario" else if(all.contains("transferencia")||all.contains("monto enviado"))"Transferencia bancaria" else "Aviso "+bank
        val suffix=Regex("(?i)(?:tarjeta|cuenta|terminacion|terminación)\\s*[:=]?\\s*(?:[*xX•-]+\\s*)*([0-9]{4})\\b").find(body)?.groupValues?.get(1)
        val dateText=Regex("(?i)(\\d{4}/\\d{2}/\\d{2}-\\d{2}:\\d{2}:\\d{2}|\\d{2}[-/]\\d{2}[-/]\\d{4}(?: a las | )\\d{2}:\\d{2}:\\d{2})").find(body)?.value
        val date=if(dateText==null)epoch else runCatching{
            val pattern=when{dateText.indexOf('/')==4->"uuuu/MM/dd-HH:mm:ss";dateText.contains(" a las ")->"dd/MM/uuuu 'a las' HH:mm:ss";else->"dd-MM-uuuu HH:mm:ss"}
            java.time.LocalDateTime.parse(dateText,java.time.format.DateTimeFormatter.ofPattern(pattern)).atZone(hn.piterespada.zeropisto.model.Ledger.zone).toInstant().toEpochMilli()
        }.getOrDefault(epoch)
        val reason=when {
            declined->"Aviso rechazado, reversado o cancelado; no se contabiliza."
            incoming&&outgoing->"Dirección ambigua; revisa el aviso."
            value==null->"Importe/moneda ambiguos o sin reconocer."
            !incoming&&!outgoing->"Tipo de movimiento no reconocido."
            all.contains("autorizad")->"Autorización: no confirma liquidación."
            else->"Comprueba el saldo real antes de confirmar."
        }
        val signed=if(declined||value==null||incoming==outgoing)null else if(incoming)value.second else -value.second
        return BankNotice(id(email,gmailId),email,gmailId,bank,merchant.take(100),value?.first,signed,date,suffix,reason,if(declined)"ignored" else "review")
    }
}
