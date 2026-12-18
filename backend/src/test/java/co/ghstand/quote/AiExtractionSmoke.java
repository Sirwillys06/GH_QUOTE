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
        check(request.path("input").get(0).path("content").get(2).path("image_url").asText().startsWith("data:image/png;base64,"));
        check(request.path("input").get(0).path("content").get(4).path("file_data").asText().startsWith("data:application/pdf;base64,"));
        check(request.path("text").path("format").path("strict").asBoolean());
        var raw=m.createObjectNode().put("status","completed");
        raw.putArray("output").addObject().putArray("content").addObject().put("type","output_text").put("text","""
            {"items":[{"description":"Stand","quantity":2,"baseUnitPrice":1000000,"evidence":"p1","warning":""},
            {"description":"Counter","quantity":null,"baseUnitPrice":null,"evidence":"p2","warning":"Ilegible"},
            {"description":"Lámpara","quantity":0,"baseUnitPrice":-1,"evidence":"p2","warning":""}],"warnings":["Revisar página 2"]}
            """);
        var result=s.parse(raw.toString());
        check(result.items().size()==3&&result.items().get(0).baseUnitPrice()==1000000L);
        check(result.items().get(1).quantity()==null&&result.items().get(1).baseUnitPrice()==null);
        check(result.items().get(2).quantity()==null&&result.items().get(2).baseUnitPrice()==null);
        try{s.request(List.of(file("fake.pdf",new byte[]{1,2,3})));throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{s.parse("{\"status\":\"incomplete\"}");throw new AssertionError();}catch(AiExtractionService.AiFailure expected){}
        try{s.parse("{\"status\":\"completed\",\"output\":[{\"content\":[{\"type\":\"refusal\"}]}]}");throw new AssertionError();}catch(AiExtractionService.AiFailure expected){}
        try{s.extract(List.of(file("page.png",png)));throw new AssertionError();}catch(AiExtractionService.AiFailure expected){check(expected.status==503);}
        System.out.println("OK: formato de solicitud, PDF multipágina, campos nulos, valores inválidos, archivos inválidos, extracción incompleta, rechazo y clave ausente.");
    }
}
