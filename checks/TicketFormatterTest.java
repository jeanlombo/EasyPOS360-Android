import com.acg.easypos360.TicketFormatter;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
public class TicketFormatterTest {
 static int count=0;
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);count++;}
 static String text(byte[] b){return new String(b,8,b.length-8,StandardCharsets.US_ASCII);}
 public static void main(String[] args){
  String src="JdeL SARL\nÉpicerie de démonstration\nPOS-123\nCoca-Cola | 2 | 2,00\nTOTAL : 5,00 USD\nPayé : 5,00\nReste : 0,00\nArticle avec un nom exceptionnellement long pour vérifier la largeur du papier thermique\n";
  byte[] x=TicketFormatter.encode(src,58),y=TicketFormatter.encode(src,80);
  check(x[0]==27&&x[1]==64,"Initialisation ESC/POS");
  check(text(x).contains("Epicerie de demonstration"),"Accents");
  check(text(x).contains("TOTAL : 5,00 USD"),"Total USD");
  check(text(x).contains("Coca-Cola | 2 | 2,00"),"Article quantité prix");
  check(Arrays.stream(text(x).split("\n")).allMatch(s->s.length()<=32),"58 mm");
  check(Arrays.stream(text(y).split("\n")).allMatch(s->s.length()<=48),"80 mm");
  check(text(TicketFormatter.encode("TOTAL : 40000 CDF",58)).contains("40000 CDF"),"CDF");
  check(!text(TicketFormatter.encode("abc\u001b\u001dxyz",58)).contains("\u001b"),"Controle caracteres");
  check(text(TicketFormatter.encode("abc\r\ndef",58)).contains("abc\ndef"),"CRLF");
  check(Arrays.stream(text(TicketFormatter.encode("A".repeat(120),58)).split("\n")).allMatch(s->s.length()<=32),"Mot long");
  boolean rejected=false;try{TicketFormatter.encode("abc",42);}catch(IllegalArgumentException e){rejected=true;}check(rejected,"Largeur invalide");
  rejected=false;try{TicketFormatter.encode(" ",58);}catch(IllegalArgumentException e){rejected=true;}check(rejected,"Ticket vide");
  System.out.println(count+" tests de formatage ESC/POS réussis.");
 }
}
