package co.ghstand.quote;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.io.*;
import java.util.zip.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bson.Document;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.data.mongodb.core.convert.*;
import static co.ghstand.quote.Models.*;
import static co.ghstand.quote.AnalyticsService.*;

public class AnalyticsSmoke {
 static void check(boolean b,String reason){if(!b)throw new AssertionError(reason);}
 static Source src(String id,long num,String root,Status status,CommissionStatus commission,String date,String seller,long base,long c){
   long sub=base+c,vat=sub*19/100;
   var time=Instant.parse(date);
   return new Source(id,num,new ClientRef("client"+seller,"100-"+seller,"Cliente "+seller),new EventRef("Evento "+id),seller,new Totals(base,c,sub,vat,sub+vat,0,sub+vat),status,commission,time,time,root==null?null:new Revision(root,1L,root));
 }
 public static void main(String[] args)throws Exception{
   var all=List.of(
     src("original",1,null,Status.PENDING,CommissionStatus.PROJECTED,"2026-01-01T04:30:00Z","A",900,100),
     src("rev1",2,"original",Status.APPROVED,CommissionStatus.PAID,"2026-01-14T12:00:00Z","A",1800,200),
     src("rev2",3,"original",Status.PENDING,CommissionStatus.PROJECTED,"2026-02-14T12:00:00Z","A",2700,300),
     src("separate",4,null,Status.PENDING,CommissionStatus.PROJECTED,"2026-02-15T12:00:00Z","B",900,100),
     src("old",5,null,Status.REJECTED,CommissionStatus.CANCELLED,"2026-02-02T12:00:00Z","B",450,50),
     src("update",6,"old",Status.APPROVED,CommissionStatus.PAYABLE,"2026-03-01T05:00:00Z","B",1350,150),
     src("draft",7,"old",Status.DRAFT,CommissionStatus.PROJECTED,"2026-03-02T12:00:00Z","B",9000,1000),
     src("declined",8,null,Status.REJECTED,CommissionStatus.CANCELLED,"2026-03-02T12:00:00Z","=1+1",400,40),
     src("outside",9,null,Status.PENDING,CommissionStatus.PROJECTED,"2027-01-01T05:00:00Z","A",900,100),
     src("unassigned",10,null,Status.APPROVED,CommissionStatus.PROJECTED,"2026-03-10T12:00:00Z","",800,0),
     src("dec2025",11,null,Status.PENDING,CommissionStatus.PROJECTED,"2026-01-01T04:59:00Z","B",800,0));
   var from=LocalDate.parse("2026-01-01");var to=LocalDate.parse("2026-03-31");var now=Instant.parse("2026-12-18T12:00:00Z");
   var r=calculate(all,new Filter(from,to,null),now);var t=r.totals();
   check(t.count()==5&&t.approved()==3&&t.pending()==1&&t.rejected()==1,"Conteos sin doble revisión");
   check(t.quoted().equals("5740")&&t.approvedAmount().equals("4300")&&t.pendingAmount().equals("1000")&&t.rejectedAmount().equals("440"),"Ingresos cotizados");
   check(t.approvedBase().equals("3950")&&t.approvedCommission().equals("350")&&t.approvedVat().equals("817")&&t.approvedGross().equals("5117"),"Componentes aprobados");
   check(t.paid().equals("200")&&t.payable().equals("150")&&t.projected().equals("100")&&t.cancelled().equals("40"),"Comisiones");
   check(t.averageApproved().equals("1433")&&t.approvalRate()==60.0,"Ticket y tasa");
   check(r.months().size()==3&&r.months().get(0).quoted().equals("2000")&&r.months().get(1).quoted().equals("1000")&&r.months().get(2).quoted().equals("2740"),"Meses según Bogotá");
   var feb=calculate(all,new Filter(LocalDate.parse("2026-02-01"),LocalDate.parse("2026-02-28"),null),now);
   check(feb.totals().count()==1&&feb.rows().get(0).id().equals("separate"),"Deduplicar antes de filtrar");
   var seller=calculate(all,new Filter(from,to,"B"),now);check(seller.totals().count()==2&&seller.totals().quoted().equals("2500"),"Filtro comercial");
   check(calculate(all,new Filter(from,to,""),now).totals().count()==1,"Comercial sin asignar");
   var empty=calculate(all,new Filter(from,to,"Ninguno"),now);check(empty.totals().count()==0&&empty.totals().approvalRate()==null&&empty.months().size()==3,"Período vacío");
   try{calculate(all,new Filter(to,from,null),now);throw new AssertionError("Rango inválido permitido");}catch(IllegalArgumentException expected){}
   var ctx=new MongoMappingContext();ctx.setSimpleTypeHolder(MongoCustomConversions.create(a->{}).getSimpleTypeHolder());ctx.afterPropertiesSet();
   var converter=new MappingMongoConverter(NoOpDbRefResolver.INSTANCE,ctx);converter.afterPropertiesSet();
   var original=BrandPdfSmoke.quote(BrandPdfSmoke.sample(),null);var doc=new Document();converter.write(original,doc);
   var read=converter.read(Source.class,doc);check(read.client().id().equals(original.client().id())&&read.totals().equals(original.totals())&&read.event().name().equals(original.event().name()),"Compatibilidad proyección Mongo");
   byte[] xlsx=AnalyticsExport.xlsx(r),pdf=AnalyticsExport.pdf(r);
   if(args.length>0){Files.write(Path.of(args[0]),xlsx);Files.write(Path.of(args[1]),pdf);}
   var entries=new HashMap<String,String>();
   try(var z=new ZipInputStream(new ByteArrayInputStream(xlsx))){ZipEntry e;while((e=z.getNextEntry())!=null)entries.put(e.getName(),new String(z.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));}
   check(entries.get("xl/workbook.xml").contains("Detalle")&&entries.get("xl/worksheets/sheet1.xml").contains("<v>5740</v>"),"Excel incluye totales");
   check(entries.get("xl/worksheets/sheet5.xml").contains("=1+1")&&!entries.get("xl/worksheets/sheet5.xml").contains("<f>"),"Texto no se ejecuta como fórmula");
   try(var p=PDDocument.load(pdf)){String txt=new PDFTextStripper().getText(p);check(txt.contains("Reporte comercial interno")&&txt.contains("Comisiones por comercial")&&txt.contains("5.740"),"Reporte PDF");}
   System.out.println("OK: agrupación de revisiones, filtros de fechas y comercial, zona horaria, indicadores, comisiones, proyección Mongo, Excel y PDF.");
 }
}
