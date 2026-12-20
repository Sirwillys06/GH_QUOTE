package co.ghstand.quote;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/analytics")
class AnalyticsController {
  final AnalyticsService service;
  AnalyticsController(AnalyticsService service){this.service=service;}
  @GetMapping AnalyticsService.Report report(@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,@RequestParam(required=false) String seller){return service.report(from,to,seller);}
  @GetMapping("/export/{format}") ResponseEntity<byte[]> export(@PathVariable String format,@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,@RequestParam(required=false) String seller){
    if(!format.equals("pdf")&&!format.equals("xlsx"))throw new IllegalArgumentException("Formato de exportación inválido");
    var r=service.report(from,to,seller);boolean pdf=format.equals("pdf");
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.parseMediaType(pdf?"application/pdf":"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
      .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=GH-Reporte-"+r.from()+"-"+r.to()+"."+format).body(pdf?AnalyticsExport.pdf(r):AnalyticsExport.xlsx(r));
  }
  @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<Map<String,String>> bad(IllegalArgumentException e){return ResponseEntity.badRequest().body(Map.of("message",e.getMessage()));}
}
