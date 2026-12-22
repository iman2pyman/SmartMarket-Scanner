package com.smartmarket.core
import java.time.DateTimeException
import java.time.LocalDate
enum class DateKind{PRODUCTION,EXPIRY,BEST_BEFORE,UNKNOWN}
data class DetectedDate(val isoDate:String,val kind:DateKind,val sourceText:String,val calendar:String,val confidence:Double)
object DateTextParser {
 private val digits=mapOf('۰' to '0','۱' to '1','۲' to '2','۳' to '3','۴' to '4','۵' to '5','۶' to '6','۷' to '7','۸' to '8','۹' to '9','٠' to '0','١' to '1','٢' to '2','٣' to '3','٤' to '4','٥' to '5','٦' to '6','٧' to '7','٨' to '8','٩' to '9')
 private val regex=Regex("(?<![0-9])(13[0-9]{2}|14[0-9]{2}|19[0-9]{2}|20[0-9]{2})[./-]([0-9]{1,2})[./-]([0-9]{1,2})(?![0-9])|(?<![0-9])([0-9]{1,2})[./-]([0-9]{1,2})[./-]([0-9]{2,4})(?![0-9])")
 fun normalizeDigits(s:String)=buildString{s.forEach{append(digits[it]?:it)}}
 fun detect(input:String):List<DetectedDate>{
  val t=normalizeDigits(input).replace('／','/');val l=t.lowercase()
  val kind=when{listOf("انقضا","انقضاء","مصرف تا","expire","expiry","use by").any(l::contains)->DateKind.EXPIRY;listOf("تولید","mfg","mfd","manufactur").any(l::contains)->DateKind.PRODUCTION;listOf("بهترین زمان","best before","best-before").any(l::contains)->DateKind.BEST_BEFORE;else->DateKind.UNKNOWN}
  return regex.findAll(t).mapNotNull{m->try{val g=m.groupValues;val pair=if(g[1].isNotEmpty()){val y=g[1].toInt();val mo=g[2].toInt();val d=g[3].toInt();if(y in 1300..1499) jalali(y,mo,d) to "jalali" else LocalDate.of(y,mo,d) to "gregorian"}else{val a=g[4].toInt();val b=g[5].toInt();val c=g[6].toInt();if(a<=12&&b<=12)return@mapNotNull null;val day=if(a>12)a else b;val month=if(a>12)b else a;LocalDate.of(if(c<100)2000+c else c,month,day) to "gregorian"};DetectedDate(pair.first.toString(),kind,m.value,pair.second,if(kind==DateKind.UNKNOWN)0.55 else 0.82)}catch(_:DateTimeException){null}catch(_:IllegalArgumentException){null}}.toList()
 }
 private fun jalali(y:Int,m:Int,d:Int):LocalDate {require(m in 1..12&&d in 1..31);val epbase=y-if(y>=0)474 else 473;val epyear=474+Math.floorMod(epbase,2820);val jd=(if(m<=7)(m-1)*31 else (m-1)*30+6)+d-1;val jdn=jd+(epyear*682-110)/2816+(epyear-1)*365+Math.floorDiv(epbase,2820)*1029983+1948320;return LocalDate.ofEpochDay((jdn-2440588).toLong())}
}