package com.acg.easypos360;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.io.ByteArrayOutputStream;
public final class TicketFormatter {
    private TicketFormatter() {}
    public static String clean(String s) {
        return Normalizer.normalize(s.replace("\r\n","\n").replace('\r','\n'),Normalizer.Form.NFD).replaceAll("\\p{M}","").replaceAll("[^\\x20-\\x7E\\n]"," ");
    }
    public static byte[] encode(String s,int width) {
        if(width!=58&&width!=80)throw new IllegalArgumentException("Largeur invalide");
        if(s==null||s.trim().isEmpty()||s.length()>40000)throw new IllegalArgumentException("Ticket vide ou trop long");
        int columns=width==58?32:48;
        StringBuilder b=new StringBuilder();
        for(String raw:clean(s).split("\n",-1)) {
            String line=raw.trim().replaceAll(" +"," ");
            while(line.length()>columns){int cut=line.lastIndexOf(' ',columns);if(cut<=0)cut=columns;b.append(line,0,cut).append('\n');line=line.substring(cut).trim();}
            b.append(line).append('\n');
        }
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] init={27,64,27,97,0,29,33,0};out.write(init,0,init.length);
        byte[] data=(b.toString()+"\n\n\n").getBytes(StandardCharsets.US_ASCII);out.write(data,0,data.length);return out.toByteArray();
    }
}
