package co.ghstand.quote;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.data.mongodb.core.convert.*;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.bson.Document;
import static co.ghstand.quote.Models.*;
public class ReleaseSmoke{
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 public static void main(String[] args)throws Exception{
  var mapper=new ObjectMapper();
  check(SequenceService.label(656L,1).equals("656 V2")&&SequenceService.label(656L,2).equals("656 V3"),"Número y versión");
  check(StyleMemory.clean("Pared de 4,00 m").equals("Pared de # m")&&StyleMemory.clean("Precio $99").isEmpty(),"Redacción");
  var translation=AiExtractionService.validated(List.of("Tablero de 15 mm"),mapper.readTree("[\"15 mm board\"]"));check(translation.size()==1,"Traducción");
  try{AiExtractionService.validated(List.of("Tablero de 15 mm"),mapper.readTree("[\"18 mm board\"]"));throw new AssertionError("Cambio de medidas");}catch(AiExtractionService.AiFailure expected){}
  var ctx=new MongoMappingContext();ctx.setSimpleTypeHolder(MongoCustomConversions.create(a->{}).getSimpleTypeHolder());ctx.afterPropertiesSet();
  var converter=new MappingMongoConverter(NoOpDbRefResolver.INSTANCE,ctx);converter.afterPropertiesSet();
  for(boolean en:List.of(true,false)){
   var event=new Event("Expo Cartagena","Centro de Convenciones","Cartagena",LocalDate.of(2027,3,15),LocalDate.of(2027,3,13),en?"en":"es");
   var item=QuoteCalculator.item(new ItemInput(en?"Warm white spotlights for the exhibition stand.":"Reflectores de luz cálida para el stand.",6,60000L,"0,10"));
   var base=BrandPdfSmoke.quote(List.of(item),new Presentation(en?"USD":"COP",en?"4000":"",false,""));
   var quote=new Quote("child","656 V2",base.client(),event,en?"Exhibition stand lighting.":"Iluminación del stand.",base.items(),"PROTECTED",base.vatRate(),base.advanceRate(),20,en?"Sample quotation.":"Cotización de ejemplo.",base.totals(),Status.PENDING,CommissionStatus.PROJECTED,"a","a",base.createdAt(),base.updatedAt(),base.issuedAt(),List.of(),new CompanySnapshot("GH STAND","","","","Cartagena"),base.presentation(),new Revision("root",656L,"root"));
   var d=new Document();converter.write(quote,d);
   var q=converter.read(Quote.class,d);
   check(q.event().equals(event)&&q.number().equals("656 V2"),"Mongo");
   var bytes=new PdfService().create(q);
   if(args.length>0)Files.write(Path.of(args[0],en?"Example-EN.pdf":"Ejemplo-ES.pdf"),bytes);
   try(var doc=PDDocument.load(bytes)){
     var text=new PDFTextStripper().getText(doc).replaceAll("\\s+"," ");
     check(text.contains("656 V2")&&text.contains("13/03/2027")&&text.contains(en?"Setup date":"Fecha de montaje")&&text.contains(en?"advance payment":"anticipo")&&!text.contains("PROTECTED"),text);
     check(text.indexOf("13/03/2027")==text.lastIndexOf("13/03/2027"),"Montaje duplicado");
     if(en)check(!text.contains("Fecha")&&!text.contains("IVA")&&!text.contains("Cotización")&&text.contains("USD 117.81"),text);
   }
  }
  System.out.println("OK: idiomas, revisión, moneda, fecha de montaje, Mongo, importes privados, traducción y memoria.");
 }
}
