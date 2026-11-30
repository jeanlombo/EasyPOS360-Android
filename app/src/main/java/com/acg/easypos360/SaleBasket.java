package com.acg.easypos360;
import java.util.Map;
/** Pure quantity rules; the journal still rechecks stock at checkout. */
final class SaleBasket {
 static void set(Map<Integer,Integer> basket,int id,int qty,int stock){
  if(id<=0||qty<0||stock<0||qty>stock)throw new IllegalArgumentException("Quantité invalide ou stock insuffisant.");
  if(qty==0){basket.remove(id);return;}
  if(!basket.containsKey(id)&&basket.size()>=100)throw new IllegalArgumentException("Maximum 100 références.");
  basket.put(id,qty);
 }
 static int units(Map<Integer,Integer> basket){long n=0;for(int q:basket.values())n+=q;return (int)Math.min(Integer.MAX_VALUE,n);}
}
