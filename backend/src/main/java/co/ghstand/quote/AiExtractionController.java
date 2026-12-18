package co.ghstand.quote;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestController
@RequestMapping("/api/ai")
class AiExtractionController {
    private final AiExtractionService service;
    private final CatalogRepository catalog;
    AiExtractionController(AiExtractionService service,CatalogRepository catalog){this.service=service;this.catalog=catalog;}
    @GetMapping("/status") Map<String,Boolean> status(){return Map.of("enabled",service.enabled());}
    @PostMapping(value="/extract",consumes="multipart/form-data")
    AiExtractionService.Extraction extract(@RequestParam("files") List<MultipartFile> files,
                                         @RequestParam("confirm") boolean confirm, @RequestParam(defaultValue="false") boolean catalogStyle){
        if(!confirm) throw new IllegalArgumentException("Confirma el envío de documentos al proveedor de IA.");
        List<String> examples=catalogStyle?catalog.findAll(org.springframework.data.domain.PageRequest.of(0,5,org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC,"updatedAt"))).getContent().stream().map(Models.CatalogItem::description).toList():List.of();
        return service.extract(files,examples);
    }
    @ExceptionHandler(AiExtractionService.AiFailure.class)
    ResponseEntity<Map<String,String>> failure(AiExtractionService.AiFailure e){
        return ResponseEntity.status(e.status).body(Map.of("message",e.getMessage()));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String,String>> bad(IllegalArgumentException e){
        return ResponseEntity.badRequest().body(Map.of("message",e.getMessage()));
    }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String,String>> large(){
        return ResponseEntity.status(413).body(Map.of("message","Archivos demasiado grandes (10 MB cada uno, 20 MB en total)."));
    }
}
