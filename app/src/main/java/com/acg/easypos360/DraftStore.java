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
    DraftStore(Context context) { super(context, "easypos_drafts.db", null, 1); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE drafts (server TEXT NOT NULL, scope TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(server,scope))");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion) { throw new IllegalStateException("Migration SQLite non définie"); }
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
}
