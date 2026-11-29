package com.acg.easypos360;

import android.content.Context;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.HashSet;
import java.util.Objects;

/** Private, durable draft storage. A stored empty array is a migration tombstone. */
final class DraftStore extends SQLiteOpenHelper {
    private static final int MAX_BYTES = 768 * 1024;
    DraftStore(Context context) { super(context, "easypos_drafts.db", null, 2); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE drafts (server TEXT NOT NULL, scope TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(server,scope))");
        createCatalog(db);
    }
    private void createCatalog(SQLiteDatabase db){db.execSQL("CREATE TABLE IF NOT EXISTS catalog_cache (server TEXT PRIMARY KEY, scope TEXT NOT NULL, payload TEXT NOT NULL, saved_at INTEGER NOT NULL)");}
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion) { if(oldVersion==1&&newVersion==2)createCatalog(db);else throw new IllegalStateException("Migration SQLite non définie"); }
    synchronized void restrictCatalog(String server,String scope){getWritableDatabase().delete("catalog_cache", "server=? AND scope<>?",new String[]{server,scope});}
    synchronized void cacheCatalog(String server,String scope,String payload) throws Exception {
        if(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_BYTES)throw new IllegalArgumentException("Catalogue trop volumineux.");
        JSONObject obj=new JSONObject(payload);validateCatalog(obj);ContentValues v=new ContentValues();v.put("server",server);v.put("scope",scope);v.put("payload",payload);v.put("saved_at",System.currentTimeMillis());
        if(getWritableDatabase().insertWithOnConflict("catalog_cache",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IllegalStateException("Catalogue non enregistré.");
    }
    synchronized JSONObject catalog(String server) throws Exception {
        try(Cursor c=getReadableDatabase().query("catalog_cache",new String[]{"scope","payload","saved_at"},"server=?",new String[]{server},null,null,null)){
            if(!c.moveToFirst())return null;JSONObject obj=new JSONObject(c.getString(1));obj.put("scope",c.getString(0));obj.put("savedAt",c.getLong(2));return obj;
        }
    }
    synchronized void appendCatalogDraft(String server,String scope,long savedAt,JSONObject draft) throws Exception {
        JSONObject current=catalog(server);if(current==null||!scope.equals(current.getString("scope"))||current.getLong("savedAt")!=savedAt||!CatalogMath.fresh(savedAt,System.currentTimeMillis()))throw new IllegalStateException("Catalogue expiré ou modifié. Rechargez la caisse en ligne.");
        String old=read(server,scope);if(old==null)throw new IllegalStateException("Ouvrez la caisse en ligne pour initialiser vos paniers.");
        JSONArray arr=new JSONArray(old);if(arr.length()>=50)throw new IllegalStateException("Limite de 50 paniers. Confirmez les anciens en ligne.");arr.put(draft);write(server,scope,old,arr.toString());
    }
    private String read(SQLiteDatabase db,String server,String scope) {
        try(Cursor c=db.query("drafts",new String[]{"payload"},"server=? AND scope=?",new String[]{server,scope},null,null,null)) {
            return c.moveToFirst()?c.getString(0):null;
        }
    }
    synchronized String read(String server,String scope) { return read(getReadableDatabase(),server,scope); }
    synchronized void write(String server,String scope,String expected,String payload) throws Exception {
        validate(payload);
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try {
            if(!Objects.equals(expected,read(db,server,scope)))throw new IllegalStateException("Paniers modifiés : actualisez et réessayez.");
            ContentValues v=new ContentValues();v.put("server",server);v.put("scope",scope);v.put("payload",payload);
            if(db.insertWithOnConflict("drafts",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IllegalStateException("Écriture SQLite impossible.");
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
    }
    synchronized int count(String server) throws Exception {
        int count=0;
        try(Cursor c=getReadableDatabase().query("drafts",new String[]{"payload"},"server=?",new String[]{server},null,null,null)) {
            while(c.moveToNext())count+=new JSONArray(c.getString(0)).length();
        }
        return count;
    }
    static void validate(String payload) throws Exception {
        if(payload==null||payload.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_BYTES)throw new IllegalArgumentException("Stockage trop volumineux.");
        JSONArray arr=new JSONArray(payload);if(arr.length()>50)throw new IllegalArgumentException("Maximum 50 paniers.");
        HashSet<String> keys=new HashSet<>();
        for(int i=0;i<arr.length();i++){
            JSONObject d=arr.getJSONObject(i);String key=d.getString("key");
            if(!key.matches("[a-f0-9]{32}")||!keys.add(key)||d.getLong("created")<=0||!(d.get("attempted") instanceof Boolean))throw new IllegalArgumentException("Référence de panier invalide.");
            double total=d.getDouble("total");if(Double.isNaN(total)||Double.isInfinite(total)||total<0)throw new IllegalArgumentException("Total invalide.");
            JSONArray lines=d.getJSONArray("lines");if(lines.length()<1||lines.length()>100)throw new IllegalArgumentException("Articles invalides.");
            HashSet<Long> ids=new HashSet<>();
            for(int j=0;j<lines.length();j++){
                JSONObject l=lines.getJSONObject(j);long id=l.getLong("id");double qty=l.getDouble("qty"),price=l.getDouble("price");
                if(id<=0||!ids.add(id)||Double.isNaN(qty)||Double.isInfinite(qty)||qty<=0||qty>100000||Double.isNaN(price)||Double.isInfinite(price)||price<0||l.getString("name").length()>1000)throw new IllegalArgumentException("Article invalide.");
            }
        }
    }
    private static void validateCatalog(JSONObject data) throws Exception {
        if(data.getString("name").length()>160)throw new IllegalArgumentException("Commerce invalide.");
        JSONArray products=data.getJSONArray("products");if(products.length()>5000)throw new IllegalArgumentException("Maximum 5000 articles.");HashSet<Long> ids=new HashSet<>();
        for(int i=0;i<products.length();i++){JSONObject p=products.getJSONObject(i);long id=p.getLong("id");double price=p.getDouble("price"),available=p.getDouble("available");
            if(id<=0||!ids.add(id)||p.getString("name").length()>1000||p.getString("barcode").length()>1000||(Double.isNaN(price)||Double.isInfinite(price))||price<0||price>1000000||(Double.isNaN(available)||Double.isInfinite(available))||available<0)throw new IllegalArgumentException("Article invalide.");}
    }
}
