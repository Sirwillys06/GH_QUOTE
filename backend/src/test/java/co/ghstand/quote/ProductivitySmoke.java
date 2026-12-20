package co.ghstand.quote;

import java.io.*;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bson.Document;
import org.springframework.data.mongodb.core.convert.*;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.data.repository.query.parser.PartTree;
import static co.ghstand.quote.Models.*;

public class ProductivitySmoke {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static void expectInvalid(Runnable run){try{run.run();}catch(IllegalArgumentException expected){return;}throw new AssertionError("Se esperaba validación");}
 public static void main(String[] args)throws Exception{
  var base=BrandPdfSmoke.quote(BrandPdfSmoke.sample(),null);
  var storage=new HashMap<String,Quote>();storage.put(base.id(),base);
  var repo=(QuoteRepository)Proxy.newProxyInstance(QuoteRepository.class.getClassLoader(),new Class[]{QuoteRepository.class},(proxy,method,arguments)->switch(method.getName()){
    case "findById" -> Optional.ofNullable(storage.get(arguments[0]));
    case "save" -> arguments[0];
    case "findByRevision_RootIdAndStatus" -> storage.values().stream().filter(q->q.revision()!=null&&q.revision().rootId().equals(arguments[0])&&q.status()==arguments[1]).toList();
    default -> throw new UnsupportedOperationException(method.getName());
  });
  var service=new QuoteService(repo,null,null,null);
  var copy=service.duplicate(base.id(),false,"test");
  check(copy.status()==Status.DRAFT&&copy.number()==null&&copy.issuedAt()==null&&copy.company()==null&&copy.revision()==null,"Duplicado debe ser nuevo borrador");
  byte[] preview=new PdfService().preview(copy,new Settings("main","GH STAND","","","","","0,19","0,60",20,""),List.of());
  try(var draftPdf=PDDocument.load(preview)){
    var text=new PDFTextStripper().getText(draftPdf);
    check(text.contains("BORRADOR")&&!text.contains("PRIVADO_")&&!text.toLowerCase().contains("comisión"),"Privacidad y marca del borrador");
  }
  expectInvalid(()->new PdfService().create(copy));
  check(copy.items().equals(base.items())&&copy.totals().equals(base.totals()),"Duplicado conserva valores");
  var revision=service.duplicate(base.id(),true,"test");
  check(revision.revision().parentId().equals(base.id())&&revision.revision().parentNumber().equals(base.number())&&revision.revision().rootId().equals(base.id()),"Vínculo de revisión");
  check(service.copy(revision,1234L,Status.PENDING,CommissionStatus.NONE,base.company(),"test","Emitida").revision().equals(revision.revision()),"Conservación de vínculo");
  check(storage.get(base.id()).equals(base),"Original intacto");
  // Check Spring Data property parsing and document conversion without a live DB.
  new PartTree("findByRevision_RootIdAndStatus",Quote.class);
  var context=new MongoMappingContext();context.setSimpleTypeHolder(MongoCustomConversions.create(a->{}).getSimpleTypeHolder());context.afterPropertiesSet();
  var converter=new MappingMongoConverter(NoOpDbRefResolver.INSTANCE,context);converter.afterPropertiesSet();
  Document stored=new Document();converter.write(base,stored);stored.remove("revision");
  var old=converter.read(Quote.class,stored);check(old.revision()==null&&old.items().size()==base.items().size(),"Lectura de documentos antiguos");
  var revisedDoc=new Document();converter.write(revision,revisedDoc);check(converter.read(Quote.class,revisedDoc).revision().equals(revision.revision()),"Lectura de documentos con revisión");

  var item=ProductivityController.validate(new CatalogInput("Counter","Mobiliario","Counter MDF blanco",600000L),null);
  check(item.baseUnitPrice()==600000L&&item.description().equals("Counter MDF blanco"),"Catálogo");
  expectInvalid(()->ProductivityController.validate(new CatalogInput("","", "x",1L),null));
  expectInvalid(()->ProductivityController.validate(new CatalogInput("x","", "x",-1L),null));
  var picture=new BufferedImage(1200,800,BufferedImage.TYPE_INT_RGB);
  var g=picture.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,1200,800);g.setColor(new Color(254,194,43));g.fillRect(120,160,960,380);g.setColor(Color.BLACK);g.drawRect(120,160,960,380);g.dispose();
  var png=new ByteArrayOutputStream();ImageIO.write(picture,"png",png);
  var normalized=ProductivityController.normalize(new ByteArrayInputStream(png.toByteArray()));
  check(normalized.width()==1200&&normalized.height()==800&&normalized.jpeg().length>0,"Normalización de imagen");
  try{ProductivityController.normalize(new ByteArrayInputStream("not an image".getBytes()));throw new AssertionError("Imagen inválida aceptada");}catch(IllegalArgumentException expected){}
  var render=new QuoteRender("r",base.id(),"Render de prueba",normalized.jpeg(),normalized.width(),normalized.height(),Instant.now());
  byte[] pdf=new PdfService().create(base,List.of(render));
  if(args.length>0)Files.write(Path.of(args[0]),pdf);
  try(var doc=PDDocument.load(pdf)){
    var text=new PDFTextStripper().getText(doc);
    check(doc.getNumberOfPages()==3&&text.contains("Anexo visual")&&text.contains("Render de prueba"),"Anexo en página independiente");
    check(text.contains("60% anticipo y saldo contra entrega")&&!text.contains("8.166.732")&&!text.contains("5.444.488"),"Forma de pago simplificada");
  }
  System.out.println("OK: duplicación, revisiones, compatibilidad Mongo, catálogo, validación de imágenes y PDF con anexo");
 }
}
