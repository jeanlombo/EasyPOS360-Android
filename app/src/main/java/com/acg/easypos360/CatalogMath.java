package com.acg.easypos360;
import java.math.BigDecimal;
import java.math.RoundingMode;

final class CatalogMath {
    static final long TTL=24*60*60*1000L;
    static boolean fresh(long saved,long now){return saved>0&&now>=saved&&now-saved<TTL;}
    static BigDecimal money(String value){return new BigDecimal(value).setScale(2,RoundingMode.HALF_UP);}
    static BigDecimal amount(String value,int qty){return money(value).multiply(BigDecimal.valueOf(qty));}
}
