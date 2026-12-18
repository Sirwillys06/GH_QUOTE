package co.ghstand.quote;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.nio.file.Files;
import java.util.List;

/** Prueba sin credenciales ni llamadas externas; ejecutable con java desde el classpath de pruebas. */
public class AiExtractionSmoke {
    static void check(boolean condition){if(!condition)throw new AssertionError();}
    static MultipartFile file(String name,byte[] bytes){
        return new MultipartFile(){
            public String getName(){return "files";}
            public String getOriginalFilename(){return name;}
            public String getContentType(){return "application/octet-stream";}
            public boolean isEmpty(){return bytes.length==0;}
            public long getSize(){return bytes.length;}
            public byte[] getBytes(){return bytes;}
            public InputStream getInputStream(){return new ByteArrayInputStream(bytes);}
            public void transferTo(File dest)throws IOException{Files.write(dest.toPath(),bytes);}
        };
    }
    public static void main(String[] args)throws Exception{
        ObjectMapper m=new ObjectMapper();
        AiExtractionService s=new AiExtractionService(m,"","gpt-6.1-terra");
        check(!s.enabled());
        byte[] png={(byte)0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a};
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(PDDocument pdf=new PDDocument()){pdf.addPage(new PDPage());pdf.addPage(new PDPage());pdf.save(out);}
        var request=s.request(List.of(file("page.png",png),file("quote.pdf",out.toByteArray())));
        check(!request.path("store").asBoolean());
        var withStyle=s.request(List.of(file("page.png",png)),List.of("Counter elaborado en MDF blanco."));
        check(withStyle.path("input").get(0).path("content").get(1).path("text").asText().contains("Counter elaborado"));
        check(withStyle.path("input").get(0).path("content").get(3).path("image_url").asText().startsWith("data:image/png;base64,"));

        check(request.path("input").get(0).path("content").get(2).path("image_url").asText().startsWith("data:image/png;base64,"));
        check(request.path("input").get(0).path("content").get(4).path("file_data").asText().startsWith("data:application/pdf;base64,"));
        check(request.path("text").path("format").path("strict").asBoolean());
        var raw=m.createObjectNode().put("status","completed");
        raw.putArray("output").addObject().putArray("content").addObject().put("type","output_text").put("text","""
            {"items":[
            {"description":"Pared de fondo, 4,00 m × 2,40 m, en estructura con banner impreso.","quantity":null,"quantityStatus":"IMPLICIT_ONE","unitPrice":null,"lineTotal":1152000,"evidence":"p1","warning":""},
            {"description":"Reflectores de luz cálida.","quantity":6,"quantityStatus":"EXPLICIT","unitPrice":null,"lineTotal":360000,"evidence":"p1","warning":""},
            {"description":"Conjunto: una mesa alta y dos sillas altas.","quantity":null,"quantityStatus":"IMPLICIT_ONE","unitPrice":null,"lineTotal":450000,"evidence":"p1","warning":""},
            {"description":"Counter","quantity":null,"quantityStatus":"UNCLEAR","unitPrice":null,"lineTotal":500000,"evidence":"p2","warning":"Ilegible"},
            {"description":"Lámpara","quantity":0,"quantityStatus":"EXPLICIT","unitPrice":-1,"lineTotal":null,"evidence":"p2","warning":""},
            {"description":"Poltronas","quantity":5,"quantityStatus":"EXPLICIT","unitPrice":250000,"lineTotal":1250000,"evidence":"p2","warning":""},
            {"description":"Partida no divisible","quantity":3,"quantityStatus":"EXPLICIT","unitPrice":null,"lineTotal":100000,"evidence":"p2","warning":""},
            {"description":"Partida inconsistente","quantity":2,"quantityStatus":"EXPLICIT","unitPrice":100000,"lineTotal":250000,"evidence":"p2","warning":""},
            {"description":"Transporte","quantity":null,"quantityStatus":"IMPLICIT_ONE","unitPrice":null,"lineTotal":null,"evidence":"p2","warning":""}],"warnings":["Revisar página 2"],"writtenSubtotal":null}
            """);
        var result=s.parse(raw.toString());
        check(result.items().size()==9);
        check(result.items().get(0).quantity()==1&&result.items().get(0).baseUnitPrice()==1152000L);
        check(result.items().get(1).quantity()==6&&result.items().get(1).baseUnitPrice()==60000L);
        check(result.items().get(2).quantity()==1&&result.items().get(2).baseUnitPrice()==450000L);
        check(result.items().get(3).quantity()==null&&result.items().get(3).baseUnitPrice()==null);
        check(result.items().get(4).quantity()==null&&result.items().get(4).baseUnitPrice()==null);
        check(result.items().get(5).baseUnitPrice()==250000L);
        check(result.items().get(6).baseUnitPrice()==null);
        check(result.items().get(7).baseUnitPrice()==null);
        check(result.items().get(8).quantity()==1&&result.items().get(8).baseUnitPrice()==null);
        // Cotización simplificada: total exacto de dos partidas y discrepancia.
        String full=raw.path("output").get(0).path("content").get(0).path("text").asText();
        var partial=(com.fasterxml.jackson.databind.node.ObjectNode)m.readTree(full);
        var rows=partial.putArray("items");
        rows.add(m.readTree(full).path("items").get(0));rows.add(m.readTree(full).path("items").get(1));
        partial.putArray("warnings");partial.put("writtenSubtotal",1512000);
        ((com.fasterxml.jackson.databind.node.ObjectNode)raw.path("output").get(0).path("content").get(0)).put("text",partial.toString());
        check(s.parse(raw.toString()).warnings().isEmpty());
        partial.put("writtenSubtotal",1512001);
        ((com.fasterxml.jackson.databind.node.ObjectNode)raw.path("output").get(0).path("content").get(0)).put("text",partial.toString());
        check(s.parse(raw.toString()).warnings().size()==1);
        try{s.request(List.of(file("fake.pdf",new byte[]{1,2,3})));throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{s.parse("{\"status\":\"incomplete\"}");throw new AssertionError();}catch(AiExtractionService.AiFailure expected){}
        try{s.parse("{\"status\":\"completed\",\"output\":[{\"content\":[{\"type\":\"refusal\"}]}]}");throw new AssertionError();}catch(AiExtractionService.AiFailure expected){}
        try{s.extract(List.of(file("page.png",png)));throw new AssertionError();}catch(AiExtractionService.AiFailure expected){check(expected.status==503);}
        System.out.println("OK: solicitud, cantidad implícita 1, conjuntos, división exacta, precios inconsistentes, campos nulos, subtotal, PDF multipágina y errores.");
    }
}
