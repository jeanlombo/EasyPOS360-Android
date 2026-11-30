package com.acg.easypos360;
import java.util.*;
final class SaleBasketTest {
 static int tests;
 static void check(boolean b){if(!b)throw new AssertionError("Test "+(tests+1));tests++;}
 static void reject(Runnable r){try{r.run();throw new AssertionError("Should reject");}catch(IllegalArgumentException e){tests++;}}
 public static void main(String[] args){Map<Integer,Integer> b=new LinkedHashMap<>();SaleBasket.set(b,1,1,5);check(b.get(1)==1);SaleBasket.set(b,1,5,5);check(SaleBasket.units(b)==5);reject(()->SaleBasket.set(b,1,6,5));check(b.get(1)==5);SaleBasket.set(b,1,4,5);check(b.get(1)==4);SaleBasket.set(b,2,2,2);check(SaleBasket.units(b)==6);SaleBasket.set(b,1,0,5);check(!b.containsKey(1));reject(()->SaleBasket.set(b,2,-1,2));reject(()->SaleBasket.set(b,3,1,0));b.clear();for(int i=1;i<=100;i++)SaleBasket.set(b,i,1,2);reject(()->SaleBasket.set(b,101,1,2));SaleBasket.set(b,100,2,2);check(SaleBasket.units(b)==101);SaleBasket.set(b,1,0,2);SaleBasket.set(b,101,1,2);check(b.size()==100);System.out.println(tests+" tests panier OK");}
}
