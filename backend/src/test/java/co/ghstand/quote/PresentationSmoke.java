package co.ghstand.quote;
import java.util.*;
import java.time.*;
import java.math.BigDecimal;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import static co.ghstand.quote.Models.*;
public class PresentationSmoke {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  var items=List.of(QuoteCalculator.item(new ItemInput("Pared de fondo",1,4000000L,"0,10")),
    QuoteCalculator.item(new ItemInput("Poltronas",3,333333L,"0")));
  BigDecimal vat=QuoteCalculator.rate("0,19"),advance=QuoteCalculator.rate("0,70");
  var cop=CommercialPresentation.calculate(items,vat,advance,null);
  var usd=CommercialPresentation.calculate(items,vat,advance,new Presentation("USD","4000",false,""));
  var unified=CommercialPresentation.calculate(items,vat,advance,new Presentation("USD","4000,00",true,"Servicio integral"));
  check(cop.subtotal()==5399999L&&cop.total()==6425999L);
  check(usd.rows().get(0).unit()==110000L&&usd.rows().get(1).unit()==8333L);
  check(usd.subtotal()==134999L&&usd.total()==160649L&&usd.advance()+usd.balance()==usd.total());
  check(unified.rows().size()==1&&unified.rows().get(0).quantity()==1&&unified.rows().get(0).unit()==usd.subtotal());
  check(unified.total()==usd.total()&&unified.components().get(1).equals("3 × Poltronas"));
  check(unified.money(unified.total()).equals("USD 1,606.49"));
  check(items.get(0).commissionTotal()==400000L&&items.size()==2);
  try{CommercialPresentation.normalize(new Presentation("USD","",true,""));throw new AssertionError();}catch(IllegalArgumentException expected){}
  try{CommercialPresentation.normalize(new Presentation("USD","0",true,""));throw new AssertionError();}catch(IllegalArgumentException expected){}
  try{CommercialPresentation.normalize(new Presentation("EUR","4000",true,""));throw new AssertionError();}catch(IllegalArgumentException expected){}
  List<Item> longItems=new ArrayList<>(items);
  for(int i=1;i<=80;i++)longItems.add(QuoteCalculator.item(new ItemInput("Componente "+i+" instalado según descripción técnica y medidas originales. Acabado en tablero melamínico, con especificaciones indicadas en el proyecto.",1,10000L,"")));
  Instant now=Instant.parse("2026-12-18T15:00:00Z");
  var quote=new Quote("test",655L,new Client("c","123","Cliente extranjero","","",""),new Event("Feria","Recinto","Cartagena",null),
      "Propuesta",longItems,"COMERCIAL_PRIVADO",vat,advance,5,"Términos",QuoteCalculator.totals(longItems,vat,advance),Status.PENDING,
      CommissionStatus.PROJECTED,"USUARIO_PRIVADO","USUARIO_PRIVADO",now,now,now,List.of(),
      new CompanySnapshot("GH STAND","","","",""),new Presentation("USD","4000",true,"Servicio integral"));
  try(PDDocument pdf=PDDocument.load(new PdfService().create(quote))){
   var text=new PDFTextStripper().getText(pdf);
   check(pdf.getNumberOfPages()>1);
   check(text.contains("Componente 1 instalado")&&text.contains("Componente 80 instalado"));
   check(text.contains("USD 1,549.99")&&text.contains("USD 1,844.49"));
   check(!text.contains("COMERCIAL_PRIVADO")&&!text.contains("USUARIO_PRIVADO")&&!text.toLowerCase().contains("comisión"));
  }
  System.out.println("OK: COP histórico, USD exacto, unificación reversible, redondeo, IVA/anticipo, tasa inválida, datos internos y PDF USD multipágina.");
 }
}
