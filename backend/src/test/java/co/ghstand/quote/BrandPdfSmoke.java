package co.ghstand.quote;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import static co.ghstand.quote.Models.*;
/** Generates the same PDF as the application, with fictional example data. */
public class BrandPdfSmoke {
 static Item item(String description,int quantity,long price){return QuoteCalculator.item(new ItemInput(description,quantity,price,""));}
 static Quote quote(List<Item> items,Presentation presentation){
    var vat=QuoteCalculator.rate("0,19");var advance=QuoteCalculator.rate("0,60");
    Instant now=Instant.parse("2026-12-18T15:00:00Z");
    return new Quote("example",1001L,new Client("example-client","900.000.000-0","Empresa Ejemplo S.A.S.","contacto@example.com","",""),
        new Event("Feria de innovación 2027","Centro de convenciones","Cartagena",LocalDate.of(2027,3,15)),
        "Propuesta de fabricación, montaje y desmontaje de un stand de exhibición de 6,00 m de ancho por 3,00 m de fondo, de acuerdo con las especificaciones descritas a continuación.",
        items,"PRIVADO_COMERCIAL",vat,advance,20,
        "• El cliente deberá entregar los archivos de impresión de acuerdo con las medidas aprobadas.\n• Las fechas y horarios de instalación se coordinarán con el recinto ferial.\n• Los cambios en los elementos después de aprobada la propuesta deberán cotizarse por separado.\n• Ejemplo de condiciones para revisión del formato; no constituye una oferta comercial real.",
        QuoteCalculator.totals(items,vat,advance),Status.PENDING,CommissionStatus.NONE,"PRIVADO_USUARIO","PRIVADO_USUARIO",now,now,now,List.of(),
        new CompanySnapshot("GH STAND","","info.ghstand@gmail.com","+57 310 510 9125","Cartagena, Colombia"),presentation);
 }
 static List<Item> sample(){return List.of(
    item("Piso para stand: plataforma con medidas generales de 6,00 m de ancho por 3,00 m de fondo, elaborada en tablero melamínico de 15 mm de espesor, color negro. Incluye acabado perimetral, nivelación de superficie y unión de módulos de acuerdo con la distribución aprobada.",1,1800000),
    item("Pared de fondo: con medidas generales de 6,00 m de ancho por 2,40 m de alto, elaborada en estructura rígida y recubierta con banner impreso en alta resolución. Incluye tensado de las gráficas, acabado de las juntas y adaptación a la distribución del stand.",1,1728000),
    item("Pared lateral: con medidas de 3,00 m de ancho por 2,40 m de alto, elaborada en bastidor de MDF con acabado en vinilo adhesivo impreso. Las gráficas se instalarán según el arte suministrado por el cliente.",1,960000),
    item("Cenefa frontal: fabricada en MDF, con medidas de 6,00 m × 0,40 m × 0,05 m. Acabado en pintura de poliuretano negro brillante; incluye aplicación de logotipo en vinilo de corte. El diseño de la pieza sigue las medidas generales indicadas en el render de referencia.",1,1650000),
    item("Counter de atención: mobiliario de 1,20 m de ancho por 0,95 m de alto y 0,45 m de fondo, elaborado en MDF. Incluye iluminación en la parte inferior, logo frontal en vinilo de corte, puerta posterior y superficie de atención en acabado melamínico.",1,850000),
    item("Exhibidor de productos: estructura de 2,20 m de alto por 0,50 m de ancho y 0,50 m de fondo. Fabricada en tablero MDF con estantes interiores, acabado vinílico y puertas de acceso. Incluye iluminación LED interior según el diseño indicado.",2,650000),
    item("Reflectores de luz cálida con fijación para estructuras del stand.",6,60000),
    item("Poltronas de atención con brazos, tapizadas en color neutro.",3,250000),
    item("Mesa alta de atención, acompañada de dos sillas altas con espaldar color negro.",1,450000),
    item("Instalación eléctrica: puntos de conexión para el mobiliario y sistema de iluminación incluidos en la propuesta. Comprende canalización y distribución interior según el diseño aprobado, sin incluir el suministro eléctrico por parte del recinto.",1,320000),
    item("Backing fotográfico: estructura autoportante con medidas generales de 2,50 m de ancho por 2,40 m de alto. Recubierta con banner impreso; incluye componentes de apoyo y acabado de unión para presentación publicitaria.",1,720000),
    item("Transporte, cargue, descargue y logística asociada a los elementos descritos en la presente propuesta, dentro del recinto ferial.",1,550000));
 }
 public static void main(String[] args)throws Exception{
   var service=new PdfService();
   byte[] pdf=service.create(quote(sample(),null));
   if(args.length>0)Files.write(Path.of(args[0]),pdf);
   try(var doc=PDDocument.load(pdf)){
     var text=new PDFTextStripper().getText(doc);
     if(doc.getNumberOfPages()<2||!text.contains("Transporte")||!text.contains("Condiciones comerciales")||text.contains("PRIVADO_"))throw new AssertionError("Ejemplo incompleto");
   }
   String longText="Primer segmento de una partida extensa. "+("Detalle constructivo con medidas originales, recubrimiento y acabado indicado por el cliente. ".repeat(90))+"MARCADOR-FINAL-UNICO";
   var longList=List.of(item(longText,1,1234567),item("Última partida",2,20000));
   byte[] longPdf=service.create(quote(longList,null));
   if(args.length>1)Files.write(Path.of(args[1]),longPdf);
   try(var doc=PDDocument.load(longPdf)){
      var text=new PDFTextStripper().getText(doc);
      if(doc.getNumberOfPages()<2||!text.replaceAll("\\s+","").contains("MARCADOR-FINAL-UNICO")||!text.contains("Última partida")||!text.contains("1.234.567"))throw new AssertionError("Partida extensa no conservada");
   }
   System.out.println("OK: muestra de cotización multipágina, partidas extensas, contenido final y privacidad.");
 }
}
