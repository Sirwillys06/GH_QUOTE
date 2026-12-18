package co.ghstand.quote;
import java.util.List;
import java.time.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static co.ghstand.quote.Models.*;
class PdfServiceTest {
 @Test void pdfHasSalePriceButNotInternalCommission() throws Exception {
   var item=QuoteCalculator.item(new ItemInput("Stand",1,5000000L,"0,10"));
   var vat=QuoteCalculator.rate("0,19");var advance=QuoteCalculator.rate("0,60");
   Instant now=Instant.parse("2026-12-18T15:00:00Z");
   var quote=new Quote("test",657L,new Client("c","123","Cliente","","",""),new Event("Feria","Recinto","Cartagena",LocalDate.of(2027,2,11)),
     "Propuesta",List.of(item),"BENEFICIARIO_PRIVADO",vat,advance,20,"Términos",QuoteCalculator.totals(List.of(item),vat,advance),
     Status.PENDING,CommissionStatus.PROJECTED,"USUARIO_PRIVADO","USUARIO_PRIVADO",now,now,now,List.of(),new CompanySnapshot("GH STAND","","","",""),null);
   byte[] bytes=new PdfService().create(quote);
   try(PDDocument doc=PDDocument.load(bytes)){String text=new PDFTextStripper().getText(doc);
     assertTrue(text.contains("5.500.000"));assertTrue(text.contains("6.545.000"));assertFalse(text.contains("5.000.000"));assertFalse(text.contains("BENEFICIARIO_PRIVADO"));assertFalse(text.contains("USUARIO_PRIVADO"));assertFalse(text.toLowerCase().contains("comisión"));}
 }
}
