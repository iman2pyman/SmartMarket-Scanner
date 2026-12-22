package com.smartmarket.core

data class BarcodeData(val raw:String,val symbology:String,val gtin:String?=null,val productionDate:String?=null,val bestBeforeDate:String?=null,val expiryDate:String?=null,val lot:String?=null)
object BarcodeParser {
 fun parse(input:String, format:String="UNKNOWN"):BarcodeData {
  val raw=input.trim(); if(raw.startsWith("]C1")||raw.startsWith("]d2")) return gs1(raw.drop(3),format)
  if(raw.startsWith("(") && (raw.contains("(17)")||raw.contains("(01)"))) return gs1(raw,format)
  val digits=raw.filter(Char::isDigit); val gtin=digits.takeIf{it.length in setOf(8,12,13,14)}
  return BarcodeData(raw,format,gtin)
 }
 private fun gs1(raw:String,format:String):BarcodeData {
  fun ai(code:String,len:Int?=null):String? { val mark="($code)"; val i=raw.indexOf(mark); if(i>=0){val s=i+mark.length;val n=raw.indexOf("(",s);return raw.substring(s,if(n>=0)n else raw.length).trim().ifEmpty{null}}; if(len!=null){val p=raw.indexOf(code);if(p>=0&&p+code.length+len<=raw.length)return raw.substring(p+code.length,p+code.length+len)};return null }
  fun dt(v:String?)=if(v!=null&&v.length==6&&v.all(Char::isDigit)) "20${v.substring(0,2)}-${v.substring(2,4)}-${v.substring(4,6)}" else v
  val gtin=ai("01",14)
  return BarcodeData(raw,format,gtin,dt(ai("11",6)),dt(ai("15",6)),dt(ai("17",6)),ai("10"))
 }
}