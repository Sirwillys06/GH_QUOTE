package co.ghstand.quote;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static co.ghstand.quote.Models.*;
class QuoteCalculatorTest {
 @Test void commissionAndVat(){
   var i=QuoteCalculator.item(new ItemInput("Counter",2,500000L,"0,10"));
   assertEquals(100000,i.commissionTotal());assertEquals(1100000,i.saleTotal());
   var t=QuoteCalculator.totals(List.of(i),QuoteCalculator.rate("0,19"),QuoteCalculator.rate("0,60"));
   assertEquals(1309000,t.total());assertEquals(785400,t.advance());assertEquals(523600,t.balance());
 }
 @Test void zeroAndOverride(){assertEquals(0,QuoteCalculator.item(new ItemInput("Montaje",1,100L,"")).commissionTotal());assertEquals(50,QuoteCalculator.item(new ItemInput("Mesa",1,1000L,"0.05")).commissionTotal());}
 @Test void invalid(){assertThrows(IllegalArgumentException.class,()->QuoteCalculator.rate("10"));assertThrows(IllegalArgumentException.class,()->QuoteCalculator.rate("-0,10"));assertThrows(IllegalArgumentException.class,()->QuoteCalculator.rate("abc"));}
 @Test void roundPerUnit(){var i=QuoteCalculator.item(new ItemInput("Partida",3,15L,"0.1"));assertEquals(2,i.commissionUnit());assertEquals(51,i.saleTotal());}
}
