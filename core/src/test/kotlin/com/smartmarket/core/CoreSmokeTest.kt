package com.smartmarket.core
fun main(){
 check(BarcodeParser.parse("6261234567890","EAN_13").gtin=="6261234567890")
 val g=BarcodeParser.parse("(01)06261234567890(17)271231(10)LOT9","DATA_MATRIX");check(g.gtin=="06261234567890");check(g.expiryDate=="2027-12-31");check(g.lot=="LOT9")
 val ds=DateTextParser.detect("تاریخ انقضا: ۱۴۰۵/۰۹/۱۰");check(ds.size==1);check(ds[0].kind==DateKind.EXPIRY);check(ds[0].calendar=="jalali")
 val c=StoreCatalog();c.putProduct(Product("6261234567890","شیر",50000));c.putProduct(Product("6261234567891","پنیر",80000));val b=Checkout(c);b.scan("6261234567890");b.scan("6261234567890");b.scan("6261234567891");check(b.total()==180000L);b.addManual("m1","ماست",60000,2);check(b.total()==300000L);b.remove("m1");check(b.total()==180000L)
 println("PASS: barcode parsing, GS1 expiry, Persian Jalali text parsing, basket arithmetic")
}