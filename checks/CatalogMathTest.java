package com.acg.easypos360;
public class CatalogMathTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        check(CatalogMath.fresh(1000,1000));
        check(CatalogMath.fresh(1000,1000+CatalogMath.TTL-1));
        check(!CatalogMath.fresh(1000,1000+CatalogMath.TTL));
        check(!CatalogMath.fresh(1000,999));
        check(!CatalogMath.fresh(0,1000));
        check(CatalogMath.amount("1.08",30).toPlainString().equals("32.40"));
        check(CatalogMath.amount("0.50",2).add(CatalogMath.amount("1.00",2)).add(CatalogMath.amount("2.00",1)).toPlainString().equals("5.00"));
        check(CatalogMath.money("1.005").toPlainString().equals("1.01"));
        System.out.println("8 tests catalogue : OK");
    }
}
