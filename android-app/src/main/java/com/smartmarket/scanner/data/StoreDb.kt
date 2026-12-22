package com.smartmarket.scanner.data
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
/** Offline local catalog and batch inventory. */
class StoreDb(context:Context):SQLiteOpenHelper(context,"smartmarket.db",null,2){
 override fun onCreate(db:SQLiteDatabase){
  db.execSQL("CREATE TABLE products(barcode TEXT PRIMARY KEY,name TEXT NOT NULL,price INTEGER NOT NULL DEFAULT 0)")
  db.execSQL("CREATE TABLE batches(id INTEGER PRIMARY KEY AUTOINCREMENT,barcode TEXT NOT NULL,quantity INTEGER NOT NULL,expiry TEXT,production TEXT,created_at INTEGER NOT NULL DEFAULT (strftime('%s','now')))")
  db.execSQL("CREATE INDEX idx_batches_barcode ON batches(barcode)")
  db.execSQL("CREATE INDEX idx_batches_expiry ON batches(expiry)")
 }
 override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){if(oldVersion<2)db.execSQL("ALTER TABLE batches ADD COLUMN production TEXT")}
 data class ProductRow(val barcode:String,val name:String,val price:Long,val quantity:Int,val nearestExpiry:String?)
 fun saveProduct(barcode:String,name:String,price:Long,quantity:Int,expiry:String?,production:String?=null){
  require(barcode.isNotBlank()&&name.isNotBlank()&&price>=0&&quantity>=0)
  writableDatabase.beginTransaction()
  try{
   writableDatabase.insertWithOnConflict("products",null,ContentValues().apply{put("barcode",barcode);put("name",name);put("price",price)},SQLiteDatabase.CONFLICT_REPLACE)
   if(quantity>0||!expiry.isNullOrBlank())writableDatabase.insert("batches",null,ContentValues().apply{put("barcode",barcode);put("quantity",quantity);put("expiry",expiry?.takeIf{it.isNotBlank()});put("production",production?.takeIf{it.isNotBlank()})})
   writableDatabase.setTransactionSuccessful()
  }finally{writableDatabase.endTransaction()}
 }
 fun findProduct(code:String):ProductRow?=readableDatabase.rawQuery("SELECT p.barcode,p.name,p.price,COALESCE(SUM(b.quantity),0),MIN(b.expiry) FROM products p LEFT JOIN batches b ON b.barcode=p.barcode WHERE p.barcode=? GROUP BY p.barcode",arrayOf(code)).use{c->if(!c.moveToFirst())null else ProductRow(c.getString(0),c.getString(1),c.getLong(2),c.getInt(3),c.getString(4))}
 fun allProducts(): List<ProductRow> =readableDatabase.rawQuery("SELECT p.barcode,p.name,p.price,COALESCE(SUM(b.quantity),0),MIN(b.expiry) FROM products p LEFT JOIN batches b ON b.barcode=p.barcode GROUP BY p.barcode ORDER BY p.name COLLATE NOCASE",null).use{c->buildList{while(c.moveToNext())add(ProductRow(c.getString(0),c.getString(1),c.getLong(2),c.getInt(3),c.getString(4)))}}
 fun reduceStock(code:String,quantity:Int){
  var left=quantity;writableDatabase.beginTransaction()
  try{
   val rows=mutableListOf<Pair<Long,Int>>()
   writableDatabase.rawQuery("SELECT id,quantity FROM batches WHERE barcode=? AND quantity>0 ORDER BY CASE WHEN expiry IS NULL THEN 1 ELSE 0 END,expiry",arrayOf(code)).use{c->while(c.moveToNext())rows.add(c.getLong(0) to c.getInt(1))}
   for((id,qty)in rows){if(left<=0)break;val take=minOf(qty,left);writableDatabase.execSQL("UPDATE batches SET quantity=quantity-? WHERE id=?",arrayOf(take,id));left-=take}
   writableDatabase.setTransactionSuccessful()
  }finally{writableDatabase.endTransaction()}
 }
}