package com.acg.easypos360;
import android.content.Context;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.*;
import java.util.UUID;

final class DayStore extends SQLiteOpenHelper {
 DayStore(Context c){super(c,"easypos_days.db",null,1);}
 @Override public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE days(server TEXT PRIMARY KEY, import_key TEXT NOT NULL, state TEXT)");db.execSQL("CREATE TABLE history(server TEXT NOT NULL, id TEXT NOT NULL, state TEXT NOT NULL, PRIMARY KEY(server,id))");}
 @Override public void onUpgrade(SQLiteDatabase d,int a,int b){throw new IllegalStateException("Migration non prévue");}
 static String key(){return UUID.randomUUID().toString().replace("-","");}
 private String get(String server,String col){try(Cursor c=getReadableDatabase().query("days",new String[]{col},"server=?",new String[]{server},null,null,null)){return c.moveToFirst()?c.getString(0):null;}}
 String begin(String server)throws Exception{JSONObject st=read(server);if(st!=null&&!st.optBoolean("synced"))throw new IllegalStateException("Une journée est déjà présente. Synchronisez-la.");String k=get(server,"import_key");if(st==null&&k!=null)return k;SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{if(st!=null){ContentValues h=new ContentValues();h.put("server",server);h.put("id",st.getJSONObject("snapshot").getString("id"));h.put("state",st.toString());db.insertWithOnConflict("history",null,h,SQLiteDatabase.CONFLICT_IGNORE);}k=key();ContentValues v=new ContentValues();v.put("server",server);v.put("import_key",k);v.putNull("state");db.insertWithOnConflict("days",null,v,SQLiteDatabase.CONFLICT_REPLACE);db.setTransactionSuccessful();return k;}finally{db.endTransaction();}}
 JSONObject read(String server)throws Exception{String s=get(server,"state");return s==null?null:new JSONObject(s);}
 void install(String server,JSONObject snap)throws Exception{if(!snap.getString("import_key").equals(get(server,"import_key")))throw new IllegalStateException("Clé import différente.");JSONObject old=read(server);if(old!=null){if(old.getJSONObject("snapshot").getString("id").equals(snap.getString("id")))return;throw new IllegalStateException("Journal déjà présent.");}JSONObject st=new JSONObject().put("snapshot",snap).put("shifts",new JSONArray()).put("closed",false).put("synced",false);save(server,st);}
 void save(String server,JSONObject state)throws Exception{ContentValues v=new ContentValues();v.put("state",state.toString());if(getWritableDatabase().update("days",v,"server=?",new String[]{server})!=1)throw new IllegalStateException("Journal introuvable.");}
 String journal(String server)throws Exception{JSONObject st=read(server);if(st==null||!st.getBoolean("closed"))throw new IllegalStateException("Clôturez les deux shifts et le Z dans Journée locale.");JSONObject snap=st.getJSONObject("snapshot");return new JSONObject().put("id",snap.getString("id")).put("import_key",snap.getString("import_key")).put("closed",true).put("shifts",st.getJSONArray("shifts")).toString();}
 void ack(String server,String id)throws Exception{JSONObject st=read(server);if(st==null||!st.getBoolean("closed")||!st.getJSONObject("snapshot").getString("id").equals(id))throw new IllegalStateException("Confirmation différente.");st.put("synced",true);save(server,st);}
 boolean pending(String server){try{JSONObject s=read(server);return s!=null&&!s.optBoolean("synced")||s==null&&get(server,"import_key")!=null;}catch(Exception ex){return true;}}
}
